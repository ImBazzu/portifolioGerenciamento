package br.com.imbazzu.frontSpring.relatorio.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/relatorios")
public class RelatorioViewController {

    @GetMapping
    public String exibirRelatorios(Model model) {
        model.addAttribute("pagina", "relatorios");
        return "relatorio/relatorios";
    }

    @GetMapping("/painel")
    public String exibirPainel(Model model) {
        model.addAttribute("pagina", "relatorios");
        model.addAttribute("relatorioSecao", "painel");
        return "relatorio/painel";
    }

    @GetMapping("/pdf-passageiros")
    public String exibirPdfPassageiros(Model model) {
        model.addAttribute("pagina", "relatorios");
        model.addAttribute("relatorioSecao", "pdf");
        return "relatorio/pdf-passageiros";
    }
}
