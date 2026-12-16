package br.com.imbazzu.frontSpring.frota;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.MensagemErroApi;
@Controller
@RequestMapping("/frota")
public class FrotaPaginaController {
    private final FrotaApi frota;
    private final MensagemErroApi erro;

    public FrotaPaginaController(FrotaApi frota, MensagemErroApi erro) {
        this.frota = frota;
        this.erro = erro;
    }

    @GetMapping
    public String inicio(@RequestParam(defaultValue = "false") boolean arquivados, Model model) {
        model.addAttribute("pagina", "frota");
        model.addAttribute("arquivados", arquivados);
        model.addAttribute("veiculos", frota.veiculos(arquivados));
        model.addAttribute("motoristas", frota.motoristas());
        model.addAttribute("tiposVeiculo", frota.tipos());
        model.addAttribute("dataAtual", LocalDate.now());
        return "frota/inicio";
    }

    @PostMapping("/veiculos")
    public String salvarVeiculo(@RequestParam(required = false) UUID id,
            @RequestParam String placa, @RequestParam String renavam,
            @RequestParam(required = false) String identificacao,
            @RequestParam(defaultValue = "false") boolean daFrota,
            @RequestParam UUID tipoVeiculoId,
            RedirectAttributes redirect) {
        try {
            frota.salvarVeiculo(id, placa, renavam, identificacao, daFrota, tipoVeiculoId);
            redirect.addFlashAttribute("sucesso", id == null ? "Veículo cadastrado." : "Veículo atualizado.");
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", erro.de(e));
        }
        return "redirect:/frota";
    }

    @GetMapping("/veiculos/{id}/observacoes")
    public String observacoes(@PathVariable UUID id,
            @RequestParam(defaultValue = "false") boolean arquivados,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "") String busca,
            @RequestParam(required = false) LocalDate inicio, @RequestParam(required = false) LocalDate fim,
            @RequestParam(defaultValue = "false") boolean somenteHistorico,
            @RequestHeader(value = "HX-Request", required = false) String hxRequest, Model model) {
        preencherObservacoes(id, arquivados, pagina, new FrotaApi.FiltrosObservacoes(busca.trim(), inicio, fim), model);
        if ("true".equalsIgnoreCase(hxRequest)) {
            model.addAttribute("modalHtmx", true);
            return somenteHistorico ? "frota/observacoes :: historico" : "frota/observacoes :: modal";
        }
        return "frota/observacoes";
    }

    @GetMapping("/observacoes/fechar")
    public String fecharObservacoes() {
        return "layout/vazio :: vazio";
    }

    @PostMapping("/veiculos/{id}/observacoes")
    public String adicionarObservacao(@PathVariable UUID id, @RequestParam LocalDate data,
            @RequestParam String observacao,
            @RequestParam(defaultValue = "") String busca,
            @RequestParam(required = false) LocalDate inicio, @RequestParam(required = false) LocalDate fim,
            @RequestHeader(value = "HX-Request", required = false) String hxRequest,
            Model model, RedirectAttributes redirect) {
        boolean htmx = "true".equalsIgnoreCase(hxRequest);
        try {
            frota.adicionarObservacao(id, data, observacao);
            if (htmx) model.addAttribute("sucesso", "Observação registrada.");
            else redirect.addFlashAttribute("sucesso", "Observação registrada.");
        } catch (RestClientResponseException e) {
            if (htmx) {
                model.addAttribute("erro", erro.de(e));
                model.addAttribute("dataObservacao", data);
                model.addAttribute("textoObservacao", observacao);
            } else {
                redirect.addFlashAttribute("erro", erro.de(e));
                redirect.addFlashAttribute("dataObservacao", data);
                redirect.addFlashAttribute("textoObservacao", observacao);
            }
        }
        if (htmx) {
            preencherObservacoes(id, false, 0, new FrotaApi.FiltrosObservacoes(busca.trim(), inicio, fim), model);
            model.addAttribute("atualizacaoOob", true);
            return "frota/observacoes :: resultadoCadastro";
        }
        return "redirect:/frota/veiculos/" + id + "/observacoes";
    }

    @PostMapping("/veiculos/{id}/observacoes/{observacaoId}/excluir")
    public String excluirObservacao(@PathVariable UUID id, @PathVariable UUID observacaoId,
            @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "") String busca,
            @RequestParam(required = false) LocalDate inicio, @RequestParam(required = false) LocalDate fim,
            @RequestHeader(value = "HX-Request", required = false) String hxRequest,
            Model model, RedirectAttributes redirect) {
        if (pagina < 0 || (inicio != null && fim != null && inicio.isAfter(fim))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Filtro ou página inválida.");
        }
        boolean htmx = "true".equalsIgnoreCase(hxRequest);
        try {
            frota.excluirObservacao(id, observacaoId);
            if (htmx) model.addAttribute("sucessoHistorico", "Observação excluída.");
            else redirect.addFlashAttribute("sucessoHistorico", "Observação excluída.");
        } catch (RestClientResponseException e) {
            if (htmx) model.addAttribute("erroHistorico", erro.de(e));
            else redirect.addFlashAttribute("erroHistorico", erro.de(e));
        }
        var filtros = new FrotaApi.FiltrosObservacoes(busca.trim(), inicio, fim);
        if (htmx) {
            preencherObservacoes(id, false, pagina, filtros, model);
            return "frota/observacoes :: historico";
        }
        redirect.addAttribute("pagina", pagina);
        redirect.addAttribute("busca", filtros.busca());
        if (inicio != null) redirect.addAttribute("inicio", inicio);
        if (fim != null) redirect.addAttribute("fim", fim);
        return "redirect:/frota/veiculos/" + id + "/observacoes";
    }

    private void preencherObservacoes(UUID id, boolean arquivados, int pagina,
            FrotaApi.FiltrosObservacoes filtros, Model model) {
        if (pagina < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Página inválida.");
        var veiculo = frota.veiculos(arquivados).stream()
                .filter(item -> item.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Veículo não encontrado."));
        model.addAttribute("pagina", "frota");
        model.addAttribute("veiculo", veiculo);
        model.addAttribute("arquivados", arquivados);
        model.addAttribute("filtros", filtros);
        if (filtros.inicio() != null && filtros.fim() != null && filtros.inicio().isAfter(filtros.fim())) {
            model.addAttribute("erroFiltro", "A data inicial não pode ser posterior à data final.");
        } else {
            var resultado = frota.observacoes(id, pagina, filtros);
            if (pagina > 0 && pagina >= resultado.totalPaginas()) {
                resultado = frota.observacoes(id, Math.max(0, resultado.totalPaginas() - 1), filtros);
            }
            model.addAttribute("observacoes", resultado);
        }
        if (!model.containsAttribute("dataObservacao")) model.addAttribute("dataObservacao", LocalDate.now());
        if (!model.containsAttribute("textoObservacao")) model.addAttribute("textoObservacao", "");
    }

    @PostMapping("/vinculos")
    public String vincular(@RequestParam UUID veiculoId, @RequestParam UUID motoristaId,
            RedirectAttributes redirect) {
        try {
            frota.vincular(veiculoId, motoristaId, LocalDate.now());
            redirect.addFlashAttribute("sucesso", "Vínculo de motorista e veículo salvo.");
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", erro.de(e));
        }
        return "redirect:/frota";
    }

    @PostMapping("/vinculos/encerrar")
    public String encerrar(@RequestParam UUID veiculoId, @RequestParam UUID motoristaId,
            @RequestParam LocalDate inicioVigencia,
            RedirectAttributes redirect) {
        try {
            frota.encerrar(veiculoId, motoristaId, inicioVigencia, LocalDate.now());
            redirect.addFlashAttribute("sucesso", "Motorista desvinculado; o histórico foi preservado.");
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", erro.de(e));
        }
        return "redirect:/frota";
    }

    @PostMapping("/vinculos/excluir")
    public String excluirVinculo(@RequestParam UUID veiculoId, @RequestParam UUID motoristaId,
            @RequestParam LocalDate inicioVigencia, @RequestParam(defaultValue = "false") boolean arquivados,
            RedirectAttributes redirect) {
        try {
            frota.excluirVinculo(veiculoId, motoristaId, inicioVigencia);
            redirect.addFlashAttribute("sucesso", "Vínculo excluído definitivamente.");
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", erro.de(e));
        }
        return "redirect:/frota" + (arquivados ? "?arquivados=true" : "");
    }

    @PostMapping("/veiculos/{id}/situacao/{acao}")
    public String situacao(@PathVariable UUID id, @PathVariable String acao,
            @RequestParam(defaultValue = "false") boolean arquivados, RedirectAttributes redirect) {
        if (!java.util.List.of("arquivar", "reativar", "excluir").contains(acao)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ação inválida.");
        }
        try {
            frota.alterarSituacao(id, acao);
            redirect.addFlashAttribute("sucesso", switch (acao) {
                case "arquivar" -> "Veículo arquivado.";
                case "reativar" -> "Veículo reativado.";
                case "excluir" -> "Veículo excluído.";
                default -> "Operação realizada.";
            });
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", erro.de(e));
        }
        return "redirect:/frota" + (arquivados ? "?arquivados=true" : "");
    }

}
