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
