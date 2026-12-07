package br.com.imbazzu.frontSpring.frota;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.MensagemErroApi;
@Controller
@RequestMapping("/multas")
public class MultaPaginaController {
    private final MultaApi multas;
    private final FrotaApi frota;
    private final MensagemErroApi erro;

    public MultaPaginaController(MultaApi multas, FrotaApi frota, MensagemErroApi erro) {
        this.multas = multas;
        this.frota = frota;
        this.erro = erro;
    }

    @GetMapping
    public String inicio(@RequestParam(defaultValue = "false") boolean arquivadas, Model model) {
        preencher(model, null, null, List.of(), arquivadas);
        return "multas/inicio";
    }

    @GetMapping("/sugestoes")
    public String buscarSugestoes(@RequestParam UUID veiculoId, @RequestParam LocalDate data, Model model) {
        preencher(model, veiculoId, data, multas.sugestoes(veiculoId, data), false);
        return "multas/inicio";
    }

    @PostMapping({"", "/{id}/editar"})
    public String salvar(@PathVariable(required = false) UUID id, @RequestParam(required = false) UUID veiculoId,
            @RequestParam(required = false) UUID motoristaId,
            @RequestParam UUID cidadeId,
            @RequestParam(required = false) String placa,
            @RequestParam(required = false) String renavam,
            @RequestParam LocalDate data, @RequestParam LocalTime hora,
            @RequestParam String codigoInfracao, @RequestParam String numeroAuto,
            @RequestParam Integer pontos, @RequestParam(required = false) String codigoBoleto,
            @RequestParam BigDecimal valor, RedirectAttributes redirect) {
        try {
            var request = new MultaApi.MultaRequest(veiculoId, motoristaId, cidadeId,
                    placa, renavam, data, hora, codigoInfracao, valor, numeroAuto, pontos, codigoBoleto);
            if (id == null) multas.cadastrar(request);
            else multas.editar(id, request);
            redirect.addFlashAttribute("sucesso", id == null ? "Multa cadastrada." : "Multa atualizada.");
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", erro.de(e));
        }
        return "redirect:/multas";
    }

    @PostMapping("/tipificacoes")
    public String salvarTipificacao(@RequestParam String codigo, @RequestParam String descricao,
            RedirectAttributes redirect) {
        try {
            multas.salvarTipificacao(codigo, descricao);
            redirect.addFlashAttribute("sucesso", "Tipificação salva.");
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", erro.de(e));
        }
        return "redirect:/multas";
    }

    @PostMapping("/{id}/status")
    public String status(@PathVariable UUID id, @RequestParam String status, RedirectAttributes redirect) {
        try {
            if (!List.of("PAGA", "PENDENTE").contains(status)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status de multa inválido.");
            }
            multas.atualizarStatus(id, status);
            redirect.addFlashAttribute("sucesso", "Status da multa atualizado.");
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", erro.de(e));
        }
        return "redirect:/multas";
    }

    @PostMapping("/{id}/situacao/{acao}")
    public String situacao(@PathVariable UUID id, @PathVariable String acao,
            @RequestParam(defaultValue = "false") boolean arquivadas, RedirectAttributes redirect) {
        if (!List.of("arquivar", "reativar", "excluir").contains(acao)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ação inválida.");
        }
        try {
            multas.alterarSituacao(id, acao);
            redirect.addFlashAttribute("sucesso", switch (acao) {
                case "arquivar" -> "Multa arquivada.";
                case "reativar" -> "Multa reativada.";
                case "excluir" -> "Multa excluída.";
                default -> "Operação realizada.";
            });
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", erro.de(e));
        }
        return "redirect:/multas" + (arquivadas ? "?arquivadas=true" : "");
    }

    private void preencher(Model model, UUID veiculoSelecionado, LocalDate dataSugestao,
            List<MultaApi.MotoristaSugestao> sugestoes, boolean arquivadas) {
        model.addAttribute("pagina", "multas");
        model.addAttribute("multas", multas.listar(arquivadas));
        model.addAttribute("arquivadas", arquivadas);
        model.addAttribute("veiculos", frota.veiculos(false));
        model.addAttribute("motoristas", frota.motoristas());
        model.addAttribute("cidades", frota.cidades());
        model.addAttribute("tipificacoes", multas.tipificacoes());
        model.addAttribute("veiculoSelecionado", veiculoSelecionado);
        model.addAttribute("dataSugestao", dataSugestao);
        model.addAttribute("sugestoes", sugestoes);
        model.addAttribute("sugestaoIds", sugestoes.stream().map(MultaApi.MotoristaSugestao::id).toList());
    }

}
