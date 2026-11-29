package br.com.imbazzu.frontSpring.relatorio.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/relatorios")
public class RelatorioAnaliseController {

    @GetMapping("/{secao:listas|cidades-destinos|agendamentos}")
    public String exibirAnalise(@PathVariable String secao, Model model) {
        model.addAttribute("pagina", "relatorios");
        model.addAttribute("relatorioSecao", secao);
        model.addAttribute("secao", secao);

        switch (secao) {
            case "listas" -> {
                model.addAttribute("titulo", "Relatório por listas");
                model.addAttribute("descricao", "Compare o volume de marcações por lista no período selecionado.");
            }
            case "cidades-destinos" -> {
                model.addAttribute("titulo", "Relatório por cidades e destinos");
                model.addAttribute("descricao", "Veja os destinos mais frequentes entre os agendamentos.");
            }
            case "agendamentos" -> {
                model.addAttribute("titulo", "Relatório de agendamentos");
                model.addAttribute("descricao", "Veja os agendamentos por data, mês e horário de saída agrupado por cidade.");
            }
            default -> throw new IllegalArgumentException("Seção de relatório não reconhecida: " + secao);
        }
        return "relatorio/analise";
    }
}
