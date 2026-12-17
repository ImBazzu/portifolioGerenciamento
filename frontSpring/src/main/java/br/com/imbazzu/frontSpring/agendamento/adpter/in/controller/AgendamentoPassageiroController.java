package br.com.imbazzu.frontSpring.agendamento.adpter.in.controller;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.AgendamentoRedirect;
import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.CarregadorOpcoesAgendamento;
import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.MensagemErroApi;
import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.MontadorObservacaoAgendamento;
import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.MontadorAgendaDia;
import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.RespostaFlash;
import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.view.PassageiroVerificadoView;
import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.view.VeiculoDisponivelView;
import br.com.imbazzu.frontSpring.agendamento.adpter.out.api.AgendamentoApi;
import br.com.imbazzu.frontSpring.agendamento.core.dto.AgendamentoAtualizarRequestDto;
import br.com.imbazzu.frontSpring.agendamento.core.dto.AgendamentoRequestDto;
import br.com.imbazzu.frontSpring.agendamento.core.dto.VerificacaoVeiculosResponseDto;
import br.com.imbazzu.frontSpring.agendamento.core.dto.VerificarVeiculosRequestDto;
import br.com.imbazzu.frontSpring.pessoa.core.porta.in.PessoaApplicationPorta;
import br.com.imbazzu.frontSpring.pessoa.core.dto.PessoaResponseDto;
import br.com.imbazzu.frontSpring.veiculo.core.TipoVeiculoUtil;
import br.com.imbazzu.frontSpring.veiculo.core.porta.in.VeiculoApplicationPorta;
import jakarta.servlet.http.HttpServletResponse;

/** Ciclo de vida do passageiro agendado: verificar, criar, editar, atribuir a veículo e excluir. */
@Controller
@RequestMapping("/agendamentos")
public class AgendamentoPassageiroController {

    // AJUSTE para o caminho real do seu modal-agendamento.html (o th:fragment "resultadoVerificacao" está nele).
    private static final String VIEW_RESULTADO_VERIFICACAO =
            "agendamento/fragmentos/modal-agendamento :: resultadoVerificacao";

    private final AgendamentoApi agendamentoApi;
    private final PessoaApplicationPorta pessoas;
    private final VeiculoApplicationPorta tiposVeiculo;
    private final CarregadorOpcoesAgendamento carregadorOpcoes;
    private final MontadorAgendaDia montadorAgenda;
    private final RespostaFlash respostaFlash;
    private final MensagemErroApi mensagemErro;

    public AgendamentoPassageiroController(
            AgendamentoApi agendamentoApi,
            PessoaApplicationPorta pessoas,
            VeiculoApplicationPorta tiposVeiculo,
            CarregadorOpcoesAgendamento carregadorOpcoes,
            MontadorAgendaDia montadorAgenda,
            RespostaFlash respostaFlash,
            MensagemErroApi mensagemErro) {
        this.agendamentoApi = agendamentoApi;
        this.pessoas = pessoas;
        this.tiposVeiculo = tiposVeiculo;
        this.carregadorOpcoes = carregadorOpcoes;
        this.montadorAgenda = montadorAgenda;
        this.respostaFlash = respostaFlash;
        this.mensagemErro = mensagemErro;
    }

    @PostMapping("/verificar-veiculos")
    public String verificarVeiculos(
            @RequestParam LocalDate data,
            @RequestParam UUID idPessoa,
            @RequestParam UUID idLista,
            @RequestParam UUID idDestino,
            @RequestParam LocalTime horarioChegada,
            @RequestParam(required = false) Integer acompanhantes,
            @RequestParam(defaultValue = "false") boolean buscarNaResidencia,
            @RequestParam(defaultValue = "false") boolean informarHorarioSaida,
            @RequestParam(required = false) UUID veiculoOrigem,
            @RequestParam(defaultValue = "false") boolean origemCarros,
            @RequestHeader(value = "HX-Request", required = false) String hxRequest,
            Model model,
            RedirectAttributes redirect) {

        VerificacaoVeiculosResponseDto resposta = null;
        PessoaResponseDto pessoa = null;
        String erro = null;
        try {
            validarListaDoVeiculoOrigem(data, veiculoOrigem, idLista);
            pessoa = pessoas.buscar(idPessoa);
            acompanhantes = acompanhantes == null ? pessoa.prioridadeAcompanhantes() : acompanhantes;
            buscarNaResidencia = pessoa.buscarNaResidencia();
            resposta = agendamentoApi.verificarVeiculos(data, new VerificarVeiculosRequestDto(
                    idPessoa, idLista, idDestino, horarioChegada, acompanhantes, informarHorarioSaida));
        } catch (RestClientResponseException e) {
            erro = mensagemErro.de(e);
        }
        if (acompanhantes == null) {
            acompanhantes = 0;
        }

        if ("true".equalsIgnoreCase(hxRequest)) {
            model.addAttribute("data", data);
            model.addAttribute("veiculoOrigem", veiculoOrigem);
            model.addAttribute("origemCarros", origemCarros);
            model.addAttribute("idPessoaSelecionada", idPessoa);
            model.addAttribute("idListaSelecionada", idLista);
            model.addAttribute("idDestinoSelecionado", idDestino);
            model.addAttribute("horarioChegadaSelecionado", horarioChegada);
            model.addAttribute("informarHorarioSaida", informarHorarioSaida);
            model.addAttribute("acompanhantesSelecionados", acompanhantes);
            model.addAttribute("buscarNaResidenciaSelecionado", buscarNaResidencia);
            model.addAttribute("maxAcompanhantes", pessoa == null ? null : pessoa.prioridadeAcompanhantes());
            model.addAttribute("verificacao", resposta);
            model.addAttribute("erroVerificacao", erro);
            model.addAttribute("veiculosDisponiveis",
                    VeiculoDisponivelView.disponiveis(resposta, null, acompanhantes, veiculoOrigem));

            var opcoes = carregadorOpcoes.carregarParaUsuario();
            carregadorOpcoes.adicionarAoModel(model, opcoes);
            model.addAttribute("listaEspecialSelecionada", opcoes.listaEmergenciaOuAlta(idLista));
            model.addAttribute("listaEmergenciaSelecionada", opcoes.listaEmergencia(idLista));
            boolean novoCarroEspecial = origemCarros && veiculoOrigem == null && opcoes.listaEmergenciaOuAlta(idLista);
            model.addAttribute("novoCarroEspecial", novoCarroEspecial);
            try {
                var agenda = agendamentoApi.buscarDia(data);
                model.addAttribute("agenda", agenda);
                montadorAgenda.dividirPorTipo(model, agenda, opcoes);
                model.addAttribute("veiculosDisponiveis",
                        VeiculoDisponivelView.disponiveis(resposta, agenda, acompanhantes, veiculoOrigem));
                if (novoCarroEspecial) {
                    var carro = opcoes.carroQuatroLugares()
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Tipo Carro indisponível."));
                    model.addAttribute("veiculosDisponiveis",
                            VeiculoDisponivelView.disponiveis(resposta, agenda, acompanhantes).stream()
                                    .filter(item -> item.idVeiculo() == null && item.idTipoVeiculo().equals(carro.id()))
                                    .toList());
                }

                if (pessoa != null) {
                    model.addAttribute("passageiroVerificado", PassageiroVerificadoView.de(
                            pessoa, opcoes.destino(idDestino).orElse(null),
                            horarioChegada, pessoa.buscarNaResidencia(), acompanhantes));
                }
            } catch (RestClientResponseException e) {
                model.addAttribute("erroVerificacao",
                        "Não foi possível carregar os dados para confirmar: %s".formatted(mensagemErro.de(e)));
            }
            return VIEW_RESULTADO_VERIFICACAO;
        }

        // Fallback sem htmx: guarda o estado e volta para a página.
        manterDadosAgendamento(
                redirect, idPessoa, idLista, idDestino, horarioChegada, acompanhantes, buscarNaResidencia);
        redirect.addFlashAttribute("informarHorarioSaida", informarHorarioSaida);
        redirect.addFlashAttribute("veiculoOrigem", veiculoOrigem);
        redirect.addFlashAttribute("origemCarros", origemCarros);
        if (resposta != null) {
            redirect.addFlashAttribute("verificacao", resposta);
        }
        if (erro != null) {
            redirect.addFlashAttribute("erro", erro);
        }
        return AgendamentoRedirect.dia(data);
    }

    @PostMapping("/passageiros")
    public String criar(
            @RequestParam LocalDate data,
            @RequestParam UUID idPessoa,
            @RequestParam UUID idLista,
            @RequestParam UUID idTipoVeiculo,
            @RequestParam UUID idDestino,
            @RequestParam LocalTime horarioChegada,
            @RequestParam(defaultValue = "false") boolean buscarNaResidencia,
            @RequestParam(defaultValue = "false") boolean informarHorarioSaida,
            @RequestParam(defaultValue = "0") int acompanhantes,
            @RequestParam(required = false) UUID idVeiculo,
            @RequestParam(defaultValue = "false") boolean confirmarMesmoDia,
            @RequestParam(required = false) UUID veiculoOrigem,
            @RequestParam(defaultValue = "false") boolean origemCarros,
            @RequestParam(defaultValue = "false") boolean abrirCarroEspecial,
            @RequestParam(required = false) String solicitante,
            @RequestParam(required = false) String motivo,
            @RequestParam(required = false) String observacao,
            RedirectAttributes redirect) {
        if (abrirCarroEspecial && (!origemCarros || veiculoOrigem != null || idVeiculo != null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dados do atendimento especial inválidos.");
        }
        validarListaEspecial(abrirCarroEspecial, idLista);
        try {
            validarListaDoVeiculoOrigem(data, veiculoOrigem, idLista);
            var idAgendamento = agendamentoApi.criar(data, new AgendamentoRequestDto(
                    idPessoa, idLista, idTipoVeiculo, idDestino,
                    horarioChegada, buscarNaResidencia, acompanhantes, idVeiculo, informarHorarioSaida,
                    confirmarMesmoDia,
                    MontadorObservacaoAgendamento.montar(observacao, solicitante, motivo), abrirCarroEspecial));
            redirect.addFlashAttribute("pessoaComprovante", idPessoa);
            if (idAgendamento != null) {
                redirect.addFlashAttribute("agendamentoComprovante", idAgendamento);
            }
            redirect.addFlashAttribute("sucesso", idVeiculo == null && !abrirCarroEspecial
                    ? "Passageiro de carro agendado para separação."
                    : "Passageiro agendado e atribuído ao veículo físico.");
            if (abrirCarroEspecial) {
                return AgendamentoRedirect.carros(data);
            }
            if (origemCarros && veiculoOrigem != null) {
                if (idVeiculo == null) {
                    redirect.addFlashAttribute("veiculoParaInsercao", veiculoOrigem);
                    redirect.addFlashAttribute("pessoaParaInsercao", idPessoa);
                    if (idAgendamento != null) {
                        redirect.addFlashAttribute("agendamentoParaInsercao", idAgendamento);
                    }
                }
                return AgendamentoRedirect.carros(data);
            }
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", mensagemErro.de(e));
            manterDadosAgendamento(
                    redirect, idPessoa, idLista, idDestino, horarioChegada, acompanhantes, buscarNaResidencia);
            redirect.addFlashAttribute("solicitanteSelecionado", solicitante);
            redirect.addFlashAttribute("motivoSelecionado", motivo);
            redirect.addFlashAttribute("observacaoSelecionada", observacao);
            redirect.addFlashAttribute("informarHorarioSaida", informarHorarioSaida);
            redirect.addFlashAttribute("veiculoOrigem", veiculoOrigem);
            redirect.addFlashAttribute("origemCarros", origemCarros);
            redirect.addFlashAttribute("novoCarroEspecial", abrirCarroEspecial);
            try {
                redirect.addFlashAttribute("verificacao", agendamentoApi.verificarVeiculos(
                        data, new VerificarVeiculosRequestDto(
                                idPessoa, idLista, idDestino, horarioChegada, acompanhantes,
                                informarHorarioSaida)));
            } catch (RestClientResponseException erroVerificacao) {
                redirect.addFlashAttribute("erroVerificacao",
                        "Não foi possível atualizar os tipos permitidos: %s"
                                .formatted(mensagemErro.de(erroVerificacao)));
            }
        }
        return AgendamentoRedirect.dia(data);
    }

    @PostMapping(value = "/passageiros", headers = "HX-Request=true")
    public void criarNoCarro(
            @RequestParam LocalDate data,
            @RequestParam UUID idPessoa,
            @RequestParam UUID idLista,
            @RequestParam UUID idTipoVeiculo,
            @RequestParam UUID idDestino,
            @RequestParam LocalTime horarioChegada,
            @RequestParam(defaultValue = "false") boolean buscarNaResidencia,
            @RequestParam(defaultValue = "false") boolean informarHorarioSaida,
            @RequestParam(defaultValue = "0") int acompanhantes,
            @RequestParam(required = false) UUID idVeiculo,
            @RequestParam(defaultValue = "false") boolean confirmarMesmoDia,
            @RequestParam(required = false) UUID veiculoOrigem,
            @RequestParam boolean origemCarros,
            @RequestParam(defaultValue = "false") boolean abrirCarroEspecial,
            @RequestParam(required = false) String solicitante,
            @RequestParam(required = false) String motivo,
            @RequestParam(required = false) String observacao,
            HttpServletResponse response) {
        if (!origemCarros) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Origem de carro obrigatória.");
        }
        if (abrirCarroEspecial ? (idVeiculo != null || veiculoOrigem != null)
                : (idVeiculo == null || veiculoOrigem == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dados do veículo de origem inválidos.");
        }
        validarListaEspecial(abrirCarroEspecial, idLista);
        try {
            validarListaDoVeiculoOrigem(data, veiculoOrigem, idLista);
            agendamentoApi.criar(data, new AgendamentoRequestDto(
                    idPessoa, idLista, idTipoVeiculo, idDestino, horarioChegada,
                    buscarNaResidencia, acompanhantes, idVeiculo, informarHorarioSaida, confirmarMesmoDia,
                    MontadorObservacaoAgendamento.montar(observacao, solicitante, motivo), abrirCarroEspecial));
            if (abrirCarroEspecial) {
                response.setHeader("HX-Redirect", AgendamentoRedirect.carros(data).replaceFirst("^redirect:", ""));
                response.setStatus(HttpServletResponse.SC_NO_CONTENT);
                return;
            }
            response.setHeader("HX-Trigger", "{\"passageiro-agendado-carro\":{\"veiculo\":\""
                    + idVeiculo + "\",\"data\":\"" + data + "\",\"pendencias\":true}}");
            response.setStatus(HttpServletResponse.SC_NO_CONTENT);
        } catch (RestClientResponseException e) {
            throw new ResponseStatusException(e.getStatusCode(), mensagemErro.de(e), e);
        }
    }

    private void validarListaEspecial(boolean abrirCarroEspecial, UUID idLista) {
        if (abrirCarroEspecial && !carregadorOpcoes.carregarParaUsuario().listaEmergenciaOuAlta(idLista)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Lista especial indisponível para o usuário.");
        }
    }

    private void validarListaDoVeiculoOrigem(LocalDate data, UUID veiculoOrigem, UUID idLista) {
        if (veiculoOrigem == null) {
            return;
        }
        var veiculo = agendamentoApi.buscarDia(data).veiculos().stream()
                .filter(item -> item.id().equals(veiculoOrigem))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT, "O veículo de origem não está mais aberto nesta data."));
        if (veiculo.idListaAbertura() != null && !veiculo.idListaAbertura().equals(idLista)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A lista deve corresponder à finalidade do veículo de origem.");
        }
        if (veiculo.idListaAbertura() == null) {
            var encaixe = carregadorOpcoes.carregarParaUsuario().listaEncaixe()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                            "A lista Encaixe está indisponível. Verifique se está ativa e liberada para o usuário."));
            if (!encaixe.id().equals(idLista)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "A inserção manual deve utilizar a lista Encaixe.");
            }
        }
    }

 @PostMapping("/{idAgendamento}/editar")
    public String editar(
            @PathVariable UUID idAgendamento,
            @RequestParam LocalDate data,
            @RequestParam UUID idTipoVeiculo,
            @RequestParam(required = false) UUID idDestino,
            @RequestParam LocalTime horarioChegada,
            @RequestParam(defaultValue = "false") boolean buscarNaResidencia,
            @RequestParam(defaultValue = "0") int acompanhantes,
            @RequestParam(required = false) UUID idVeiculo,
            @RequestParam(required = false) String observacao,
            @RequestParam(defaultValue = "false") boolean paginaCarros,
            @RequestParam(required = false) UUID retornarAoVeiculo,
            RedirectAttributes redirect) {
        try {
            // TRATAMENTO DE SEGURANÇA: Se o idDestino vier nulo, busca o agendamento atual e mantém o destino antigo
            UUID destinoFinal = idDestino;
            if (destinoFinal == null) {
                var agendamentoAtual = agendamentoApi.buscarPorId(idAgendamento); // Ajuste para o método que busca o agendamento atual na sua API
                destinoFinal = agendamentoAtual.idDestino();
            }

            agendamentoApi.atualizar(idAgendamento, new AgendamentoAtualizarRequestDto(
                    idTipoVeiculo, destinoFinal, horarioChegada, buscarNaResidencia, acompanhantes, idVeiculo,
                    observacao));
            
            redirect.addFlashAttribute("sucesso", "Agendamento atualizado.");
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", mensagemErro.de(e));
        }
        if (retornarAoVeiculo != null) {
            redirect.addFlashAttribute("retornarAoVeiculo", retornarAoVeiculo);
        }
        return AgendamentoRedirect.retorno(paginaCarros, data);
    }

    @PostMapping(value = "/{idAgendamento}/editar", headers = "HX-Request=true", params = "idVeiculo")
    public ResponseEntity<String> editarNoCarro(
            @PathVariable UUID idAgendamento, @RequestParam LocalDate data,
            @RequestParam UUID idTipoVeiculo, @RequestParam(required = false) UUID idDestino,
            @RequestParam LocalTime horarioChegada,
            @RequestParam(defaultValue = "false") boolean buscarNaResidencia,
            @RequestParam(defaultValue = "0") int acompanhantes,
            @RequestParam UUID idVeiculo,
            @RequestParam(required = false) String observacao) {
        try {
            UUID destino = idDestino == null ? agendamentoApi.buscarPorId(idAgendamento).idDestino() : idDestino;
            agendamentoApi.atualizar(idAgendamento, new AgendamentoAtualizarRequestDto(
                    idTipoVeiculo, destino, horarioChegada, buscarNaResidencia, acompanhantes, idVeiculo,
                    observacao));
            return ResponseEntity.noContent()
                    .header("HX-Trigger", "{\"carro-atualizado\":{\"veiculo\":\""
                            + idVeiculo + "\",\"data\":\"" + data + "\",\"pendencias\":true}}")
                    .build();
        } catch (RestClientResponseException e) {
            return ResponseEntity.status(e.getStatusCode())
                    .contentType(new MediaType("text", "plain", java.nio.charset.StandardCharsets.UTF_8))
                    .body(mensagemErro.de(e));
        }
    }

    // OBS: /atribuir-direto e /{id}/veiculo fazem a mesma coisa. Veja qual template usa cada um e elimine um.
    @PostMapping("/atribuir-direto")
    public String atribuirDireto(
            @RequestParam(required = false) List<UUID> idAgendamentos,
            @RequestParam(required = false) UUID idAgendamento,
            @RequestParam UUID idVeiculo,
            @RequestParam LocalDate data,
            @RequestParam(defaultValue = "false") boolean paginaCarros,
            RedirectAttributes redirect) {
        redirect.addFlashAttribute("retornarAoVeiculo", idVeiculo);
        var selecionados = idAgendamentos == null || idAgendamentos.isEmpty()
                ? (idAgendamento == null ? List.<UUID>of() : List.of(idAgendamento))
                : idAgendamentos;
        if (selecionados.isEmpty()) {
            redirect.addFlashAttribute("erro", "Selecione ao menos um passageiro para inserir no veículo.");
            return AgendamentoRedirect.retorno(paginaCarros, data);
        }
        try {
            if (selecionados.size() == 1) {
                agendamentoApi.atribuir(selecionados.getFirst(), idVeiculo);
            } else {
                agendamentoApi.atribuirVarios(selecionados, idVeiculo);
            }
            redirect.addFlashAttribute("sucesso", selecionados.size() == 1
                    ? "Passageiro inserido no veículo com sucesso."
                    : selecionados.size() + " passageiros inseridos no veículo com sucesso.");
            return AgendamentoRedirect.retorno(paginaCarros, data)
                    + (paginaCarros ? "#carro-" + idVeiculo : "");
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", mensagemErro.de(e));
            return AgendamentoRedirect.retorno(paginaCarros, data);
        }
    }

    @PostMapping(value = "/atribuir-direto", headers = "HX-Request=true")
    public void atribuirDiretoNoCarro(@RequestParam(required = false) List<UUID> idAgendamentos,
            @RequestParam(required = false) UUID idAgendamento, @RequestParam UUID idVeiculo,
            @RequestParam LocalDate data, @RequestParam(defaultValue = "false") boolean paginaCarros,
            HttpServletResponse response) {
        var selecionados = idAgendamentos == null || idAgendamentos.isEmpty()
                ? (idAgendamento == null ? List.<UUID>of() : List.of(idAgendamento))
                : idAgendamentos;
        if (selecionados.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selecione ao menos um passageiro.");
        }
        try {
            if (selecionados.size() == 1) {
                agendamentoApi.atribuir(selecionados.getFirst(), idVeiculo);
            } else {
                agendamentoApi.atribuirVarios(selecionados, idVeiculo);
            }
            if (paginaCarros) {
                notificarCarroEPendencias(response, idVeiculo, data);
            } else {
                response.setHeader("HX-Trigger", "{\"agenda-atualizada\":{\"veiculo\":\""
                        + idVeiculo + "\",\"data\":\"" + data + "\"}}");
                response.setStatus(HttpServletResponse.SC_NO_CONTENT);
            }
        } catch (RestClientResponseException e) {
            throw new ResponseStatusException(e.getStatusCode(), mensagemErro.de(e), e);
        }
    }

    @PostMapping("/{idAgendamento}/veiculo")
    public String atribuirVeiculo(
            @PathVariable UUID idAgendamento,
            @RequestParam UUID idVeiculo,
            @RequestParam LocalDate data,
            @RequestParam(defaultValue = "false") boolean paginaCarros,
            RedirectAttributes redirect) {
        return respostaFlash.executar(
                redirect,
                "Passageiro atribuído ao veículo.",
                AgendamentoRedirect.retorno(paginaCarros, data),
                () -> agendamentoApi.atribuir(idAgendamento, idVeiculo));
    }

    @PostMapping("/{idAgendamento}/remover-veiculo")
    public String removerVeiculo(
            @PathVariable UUID idAgendamento,
            @RequestParam LocalDate data,
            @RequestParam(defaultValue = "false") boolean paginaCarros,
            @RequestParam(required = false) UUID retornarAoVeiculo,
            RedirectAttributes redirect) {
        if (retornarAoVeiculo != null) redirect.addFlashAttribute("retornarAoVeiculo", retornarAoVeiculo);
        return respostaFlash.executar(
                redirect,
                "Passageiro removido do veículo.",
                AgendamentoRedirect.retorno(paginaCarros, data),
                () -> agendamentoApi.removerDoVeiculo(idAgendamento));
    }

    @PostMapping(value = "/{idAgendamento}/remover-veiculo", headers = "HX-Request=true")
    public void removerVeiculoNoCarro(@PathVariable UUID idAgendamento, @RequestParam LocalDate data,
            HttpServletResponse response) {
        try {
            var agendamento = agendamentoApi.buscarPorId(idAgendamento);
            if (!data.equals(agendamento.data()) || agendamento.idVeiculoAberto() == null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "O passageiro não está mais neste veículo.");
            }
            agendamentoApi.removerDoVeiculo(idAgendamento);
            notificarCarroEPendencias(response, agendamento.idVeiculoAberto(), data);
        } catch (RestClientResponseException e) {
            throw new ResponseStatusException(e.getStatusCode(), mensagemErro.de(e), e);
        }
    }

    private void notificarCarroEPendencias(HttpServletResponse response, UUID idVeiculo, LocalDate data) {
        response.setHeader("HX-Trigger", "{\"carro-atualizado\":{\"veiculo\":\""
                + idVeiculo + "\",\"data\":\"" + data + "\",\"pendencias\":true}}");
        response.setStatus(HttpServletResponse.SC_NO_CONTENT);
    }

    @PostMapping("/{idAgendamento}/excluir")
    public String excluir(
            @PathVariable UUID idAgendamento,
            @RequestParam LocalDate data,
            @RequestParam(defaultValue = "false") boolean paginaCarros,
            RedirectAttributes redirect) {
        return respostaFlash.executar(
                redirect,
                "Agendamento cancelado excluído.",
                AgendamentoRedirect.retorno(paginaCarros, data),
                () -> agendamentoApi.remover(idAgendamento));
    }

    @PostMapping("/{idAgendamento}/cancelar")
    public String cancelar(
            @PathVariable UUID idAgendamento,
            @RequestParam LocalDate data,
            @RequestParam(defaultValue = "false") boolean paginaCarros,
            @RequestParam(required = false) String motivo,
            RedirectAttributes redirect) {
        return respostaFlash.executar(
                redirect,
                "Viagem cancelada. O registro foi mantido no histórico.",
                AgendamentoRedirect.retorno(paginaCarros, data),
                () -> agendamentoApi.cancelar(idAgendamento, motivo));
    }

    private void manterDadosAgendamento(
            RedirectAttributes redirect,
            UUID idPessoa,
            UUID idLista,
            UUID idDestino,
            LocalTime horarioChegada,
            int acompanhantes,
            boolean buscarNaResidencia) {
        redirect.addFlashAttribute("idPessoaSelecionada", idPessoa);
        redirect.addFlashAttribute("idListaSelecionada", idLista);
        redirect.addFlashAttribute("idDestinoSelecionado", idDestino);
        redirect.addFlashAttribute("horarioChegadaSelecionado", horarioChegada);
        redirect.addFlashAttribute("acompanhantesSelecionados", acompanhantes);
        redirect.addFlashAttribute("buscarNaResidenciaSelecionado", buscarNaResidencia);
    }
}
