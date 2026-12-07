package br.com.imbazzu.frontSpring.motorista;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.AgendamentoRedirect;
import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.MensagemErroApi;
import br.com.imbazzu.frontSpring.frota.FrotaApi;
import org.springframework.web.util.UriComponentsBuilder;
import jakarta.servlet.http.HttpServletResponse;

@Controller
@RequestMapping("/motoristas")
public class MotoristaPaginaController {
    private final MotoristaApi api;
    private final MensagemErroApi erro;
    private final FrotaApi frota;

    public MotoristaPaginaController(MotoristaApi api, MensagemErroApi erro, FrotaApi frota) {
        this.api = api;
        this.erro = erro;
        this.frota = frota;
    }

    @GetMapping
    public String inicio(@RequestParam(defaultValue = "") String nome,
            @RequestParam(required = false) UUID categoria,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "false") boolean arquivados, Model model) {
        preencher(model, nome, categoria, pagina, arquivados);
        model.addAttribute("categoriasArquivadas", api.categoriasArquivadas());
        return "motorista/inicio";
    }

    @GetMapping("/selecionar/{veiculo}")
    public String selecionar(@PathVariable UUID veiculo, @RequestParam LocalDate data,
            @RequestParam(defaultValue = "false") boolean carros,
            @RequestParam(defaultValue = "") String nome,
            @RequestParam(required = false) UUID categoria,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "false") boolean modalConteudo,
            @RequestParam(defaultValue = "false") boolean paginaSelecao,
            @RequestParam(required = false) UUID novoVeiculo,
            @RequestHeader(value = "HX-Request", required = false) String hxRequest, Model model) {
        preencher(model, nome, categoria, pagina, false);
        model.addAttribute("veiculo", veiculo);
        model.addAttribute("data", data);
        model.addAttribute("carros", carros);
        model.addAttribute("novoVeiculo", novoVeiculo);
        var atribuicaoAtual = api.atribuicao(veiculo, data);
        model.addAttribute("motoristaSelecionadoId",
                atribuicaoAtual.motoristaId());
        model.addAttribute("horarioChegadaAtual",
                atribuicaoAtual.horarioChegada());
        var resultado = (MotoristaApi.Pagina) model.getAttribute("resultado");
        model.addAttribute("frotaViagem", api.opcoesFrota(veiculo, data,
                resultado.content().stream().map(MotoristaApi.Motorista::id).toList()));
        if ("true".equalsIgnoreCase(hxRequest)) {
            model.addAttribute("modalMotorista", !paginaSelecao);
            return modalConteudo || paginaSelecao
                    ? "motorista/selecionar :: selecao" : "motorista/modal-selecionar :: modal";
        }
        return "motorista/selecionar";
    }

    @GetMapping("/selecionar/{veiculo}/resumo")
    public String resumoViagem(@PathVariable UUID veiculo, @RequestParam LocalDate data,
            @RequestParam(defaultValue = "true") boolean carros, Model model) {
        model.addAttribute("veiculo", veiculo);
        model.addAttribute("data", data);
        model.addAttribute("carros", carros);
        model.addAttribute("atribuicao", api.atribuicao(veiculo, data));
        model.addAttribute("frotaViagem", api.opcoesFrota(veiculo, data, java.util.List.of()));
        return "motorista/viagem :: resumo";
    }

    @GetMapping("/selecionar/{veiculo}/visao-geral")
    public String visaoGeralViagem(@PathVariable UUID veiculo, @RequestParam LocalDate data, Model model) {
        model.addAttribute("atribuicao", api.atribuicao(veiculo, data));
        var frotaViagem = api.opcoesFrota(veiculo, data, java.util.List.of());
        model.addAttribute("frotaViagem", frotaViagem);
        model.addAttribute("veiculoSelecionado", frotaViagem.veiculos().stream()
                .filter(v -> v.id().equals(frotaViagem.atual())).findFirst().orElse(null));
        return "motorista/viagem :: visaoGeral";
    }

    @GetMapping("/selecionar/{veiculo}/buscar")
    public String buscarParaViagem(@PathVariable UUID veiculo, @RequestParam LocalDate data,
            @RequestParam(defaultValue = "") String nome, Model model) {
        var motoristas = nome.isBlank() ? java.util.List.<MotoristaApi.Motorista>of()
                : api.buscar(nome.trim(), null, 0).content();
        model.addAttribute("motoristas", motoristas);
        model.addAttribute("termo", nome.trim());
        model.addAttribute("sugestoes", motoristas.isEmpty() ? java.util.Map.of()
                : api.opcoesFrota(veiculo, data, motoristas.stream().map(MotoristaApi.Motorista::id).toList()).sugestoes());
        return "motorista/viagem :: resultados";
    }

    @GetMapping("/selecionar/{veiculo}/catalogo")
    public String catalogoParaViagem(@PathVariable UUID veiculo, @RequestParam LocalDate data,
            @RequestParam(defaultValue = "") String nome, @RequestParam(required = false) UUID categoria,
            @RequestParam(defaultValue = "0") int pagina, Model model) {
        var resultado = api.buscar(nome, categoria, pagina);
        model.addAttribute("veiculo", veiculo);
        model.addAttribute("data", data);
        model.addAttribute("nome", nome);
        model.addAttribute("categoriaSelecionada", categoria);
        model.addAttribute("categorias", api.categorias());
        model.addAttribute("resultado", resultado);
        model.addAttribute("sugestoes", api.opcoesFrota(veiculo, data,
                resultado.content().stream().map(MotoristaApi.Motorista::id).toList()).sugestoes());
        return "motorista/viagem :: catalogoMotoristas";
    }

    @GetMapping("/selecionar/{veiculo}/chegada")
    public String chegadaViagem(@PathVariable UUID veiculo, @RequestParam LocalDate data,
            @RequestParam(defaultValue = "true") boolean carros, Model model) {
        model.addAttribute("veiculo", veiculo);
        model.addAttribute("data", data);
        model.addAttribute("carros", carros);
        model.addAttribute("chegada", api.atribuicao(veiculo, data).horarioChegada());
        return "motorista/viagem :: chegada";
    }

    @PostMapping("/selecionar/{veiculo}/chegada")
    public String salvarChegada(@PathVariable UUID veiculo, @RequestParam LocalDate data,
            @RequestParam(required = false) LocalTime horarioChegada,
            @RequestParam(defaultValue = "true") boolean carros,
            @RequestHeader(value = "HX-Request", required = false) String hxRequest,
            HttpServletResponse response, Model model, RedirectAttributes redirect) {
        try {
            api.atualizarChegada(veiculo, data, horarioChegada);
            if ("true".equalsIgnoreCase(hxRequest)) {
                response.setHeader("HX-Trigger",
                        "{\"chegada-atualizada\":{\"veiculo\":\"" + veiculo + "\",\"data\":\"" + data + "\"}}");
                return chegadaViagem(veiculo, data, carros, model);
            }
            redirect.addFlashAttribute("sucesso", "Chegada atualizada.");
        } catch (RestClientResponseException e) {
            if ("true".equalsIgnoreCase(hxRequest)) throw new ResponseStatusException(e.getStatusCode(), erro.de(e), e);
            redirect.addFlashAttribute("erro", erro.de(e));
        }
        redirect.addFlashAttribute("retornarAoVeiculo", veiculo);
        return AgendamentoRedirect.retorno(carros, data);
    }

    @PostMapping("/selecionar/{veiculo}/cadastrar-veiculo")
    public String cadastrarVeiculo(@PathVariable UUID veiculo, @RequestParam LocalDate data,
            @RequestParam(defaultValue = "false") boolean carros,
            @RequestParam(defaultValue = "") String nome,
            @RequestParam(required = false) UUID categoria,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "false") boolean modalMotorista,
            @RequestParam String placa, @RequestParam String renavam,
            @RequestParam(required = false) String identificacao,
            @RequestParam(defaultValue = "false") boolean daFrota,
            @RequestHeader(value = "HX-Request", required = false) String hxRequest,
            Model model, RedirectAttributes redirect) {
        try {
            var opcoes = api.opcoesFrota(veiculo, data, java.util.List.of());
            var criado = frota.criarVeiculo(placa, renavam, identificacao, daFrota, opcoes.tipoVeiculoId());
            if ("true".equalsIgnoreCase(hxRequest)) {
                model.addAttribute("veiculoCadastrado", true);
                return selecionar(veiculo, data, carros, nome, categoria, pagina, true, !modalMotorista,
                        criado.id(), hxRequest, model);
            }
            redirect.addFlashAttribute("sucesso", "Veículo cadastrado sem vínculo permanente. Salve-o na viagem ou selecione um motorista.");
            return "redirect:" + UriComponentsBuilder.fromPath("/motoristas/selecionar/{id}")
                    .queryParam("data", data).queryParam("carros", carros).queryParam("nome", nome)
                    .queryParamIfPresent("categoria", java.util.Optional.ofNullable(categoria))
                    .queryParam("pagina", pagina).queryParam("novoVeiculo", criado.id())
                    .buildAndExpand(veiculo).encode().toUriString();
        } catch (RestClientResponseException e) {
            if ("true".equalsIgnoreCase(hxRequest)) throw new ResponseStatusException(e.getStatusCode(), erro.de(e), e);
            redirect.addFlashAttribute("erro", erro.de(e));
            redirect.addFlashAttribute("cadastroVeiculoAberto", true);
            redirect.addFlashAttribute("placaVeiculo", placa);
            redirect.addFlashAttribute("renavamVeiculo", renavam);
            redirect.addFlashAttribute("identificacaoVeiculo", identificacao);
            redirect.addFlashAttribute("veiculoDaFrota", daFrota);
            return "redirect:" + UriComponentsBuilder.fromPath("/motoristas/selecionar/{id}")
                    .queryParam("data", data).queryParam("carros", carros).buildAndExpand(veiculo).encode().toUriString();
        }
    }

    @PostMapping("/selecionar/{veiculo}/viagem")
    public String atribuirViagem(@PathVariable UUID veiculo, @RequestParam LocalDate data,
                @RequestParam(defaultValue = "false") boolean carros, @RequestParam(required = false) UUID motoristaId,
                @RequestParam(required = false) UUID veiculoFrotaId,
                @RequestParam(required = false) LocalTime horarioChegada,
                @RequestHeader(value = "HX-Request", required = false) String hxRequest,
                HttpServletResponse response, RedirectAttributes redirect) {
            try {
                api.atribuirViagem(veiculo, motoristaId, veiculoFrotaId, horarioChegada);
                if ("true".equalsIgnoreCase(hxRequest)) {
                    response.setHeader("HX-Trigger", "{\"motorista-atualizado\":{\"veiculo\":\"" + veiculo + "\",\"data\":\"" + data + "\"}}");
                    response.setStatus(HttpServletResponse.SC_NO_CONTENT);
                    return null;
                }

                redirect.addFlashAttribute("sucesso", "Motorista e veículo selecionados.");
            } catch (RestClientResponseException e) {
                if ("true".equalsIgnoreCase(hxRequest)) throw new ResponseStatusException(e.getStatusCode(), erro.de(e), e);
                redirect.addFlashAttribute("erro", erro.de(e));
            }

            if (carros) redirect.addFlashAttribute("retornarAoVeiculo", veiculo);
            return AgendamentoRedirect.retorno(carros, data);
    }

    @PostMapping("/selecionar/{veiculo}/motorista-veiculo")
    public String salvarMotoristaVeiculo(@PathVariable UUID veiculo, @RequestParam LocalDate data,
            @RequestParam(required = false) UUID motoristaId, @RequestParam(required = false) UUID veiculoFrotaId,
            @RequestParam(defaultValue = "true") boolean carros,
            @RequestHeader(value = "HX-Request", required = false) String hxRequest,
            HttpServletResponse response, RedirectAttributes redirect) {
        try {
            api.atualizarMotoristaVeiculo(veiculo, motoristaId, veiculoFrotaId);
            if ("true".equalsIgnoreCase(hxRequest)) {
                response.setHeader("HX-Trigger", "{\"motorista-atualizado\":{\"veiculo\":\"" + veiculo + "\",\"data\":\"" + data + "\"}}");
                response.setStatus(HttpServletResponse.SC_NO_CONTENT);
                return null;
            }
            redirect.addFlashAttribute("sucesso", "Motorista e veículo atualizados.");
        } catch (RestClientResponseException e) {
            if ("true".equalsIgnoreCase(hxRequest)) throw new ResponseStatusException(e.getStatusCode(), erro.de(e), e);
            redirect.addFlashAttribute("erro", erro.de(e));
        }
        redirect.addFlashAttribute("retornarAoVeiculo", veiculo);
        return AgendamentoRedirect.retorno(carros, data);
    }

    private void preencher(Model model, String nome, UUID categoria, int pagina, boolean arquivados) {
        model.addAttribute("pagina", "motoristas");
        model.addAttribute("nome", nome);
        model.addAttribute("categoriaSelecionada", categoria);
        model.addAttribute("categorias", api.categorias());
        model.addAttribute("arquivados", arquivados);
        model.addAttribute("resultado", arquivados ? api.buscar(nome, categoria, true, pagina) : api.buscar(nome, categoria, pagina));
    }

    @PostMapping({"/{id}/situacao/{acao}", "/categorias/{id}/situacao/{acao}"})
    public String situacao(@PathVariable UUID id, @PathVariable String acao,
            @RequestParam(defaultValue = "false") boolean arquivados,
            jakarta.servlet.http.HttpServletRequest request, RedirectAttributes redirect) {
        if (!java.util.List.of("arquivar", "reativar", "excluir").contains(acao)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ação inválida.");
        }
        boolean categoria = request.getRequestURI().contains("/categorias/");
        try {
            api.alterarSituacao(id, categoria, acao);
            redirect.addFlashAttribute("sucesso", "Operação realizada.");
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", erro.de(e));
        }
        return "redirect:/motoristas" + (arquivados ? "?arquivados=true" : "");
    }

    @PostMapping("/categorias")
    public String categoria(@RequestParam(required = false) UUID id, @RequestParam String nome,
            RedirectAttributes redirect) {
        try {
            api.salvarCategoria(id, nome);
            redirect.addFlashAttribute("sucesso", "Categoria salva.");
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", erro.de(e));
            if (id == null) redirect.addFlashAttribute("categoriaNova", nome);
        }
        return "redirect:/motoristas";
    }

    @PostMapping
    public String salvar(@RequestParam(required = false) UUID id, @RequestParam String nome,
            @RequestParam String telefone, @RequestParam UUID categoriaId, RedirectAttributes redirect) {
        try {
            api.salvar(id, nome, telefone, categoriaId);
            redirect.addFlashAttribute("sucesso", "Motorista salvo.");
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", erro.de(e));
            if (id == null) {
                redirect.addFlashAttribute("novoNome", nome);
                redirect.addFlashAttribute("novoTelefone", telefone);
                redirect.addFlashAttribute("novaCategoria", categoriaId);
            }
        }
        return "redirect:/motoristas";
    }

    @PostMapping("/selecionar/{veiculo}")
    public String atribuir(@PathVariable UUID veiculo, @RequestParam LocalDate data,
            @RequestParam(defaultValue = "false") boolean carros,
            @RequestParam(required = false) UUID motoristaId,
            @RequestParam(required = false) LocalTime horarioChegada,
            @RequestHeader(value = "HX-Request", required = false) String hxRequest,
            HttpServletResponse response, RedirectAttributes redirect) {
        try {
            if (horarioChegada == null) api.atribuir(veiculo, motoristaId);
            else api.atribuir(veiculo, motoristaId, horarioChegada);
            if ("true".equalsIgnoreCase(hxRequest)) {
                response.setHeader("HX-Trigger", "{\"motorista-atualizado\":{\"veiculo\":\"" + veiculo + "\",\"data\":\"" + data + "\"}}");
                response.setStatus(HttpServletResponse.SC_NO_CONTENT);
                return null;
            }
            redirect.addFlashAttribute("sucesso", motoristaId == null ? "Motorista retirado." : "Motorista selecionado.");
        } catch (RestClientResponseException e) {
            if ("true".equalsIgnoreCase(hxRequest)) {
                throw new ResponseStatusException(e.getStatusCode(), erro.de(e), e);
            }
            redirect.addFlashAttribute("erro", erro.de(e));
        }
        return AgendamentoRedirect.retorno(carros, data);
    }
}
