package br.com.imbazzu.frontSpring.relatorio.controller;

import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletResponse;

@Controller
public class RelatorioPainelController {
    private final RelatorioConsulta consulta;

    public RelatorioPainelController(RelatorioConsulta consulta) {
        this.consulta = consulta;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PorData(LocalDate data, Long quantidade, Long cancelados) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PorDestino(String destino, Long quantidade) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Frequente(String nome, String especificacao, Long totalAgendamentos) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PorEspecificacao(String especificacao, Long quantidade) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Agendamentos(Long totalAgendamentos, Long agendamentosCancelados,
            List<PorData> agendamentosPorData, List<PorDestino> agendamentosPorDestino) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Pessoas(Long totalPessoas, Long pessoasAtivas, Long pessoasArquivadas,
            List<Frequente> pessoasMaisFrequentes, List<PorEspecificacao> pessoasPorEspecificacao) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Veiculos(Long totalVeiculos, Long veiculosAtivos, Long veiculosArquivados) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Operacional(Long agendamentosAlocados, Long agendamentosSemVeiculo, Long agendamentosCancelados) {}

    @GetMapping("/relatorios/painel/{tipo:agendamentos|pessoas|veiculos|operacional}")
    public String painel(@PathVariable String tipo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            Model model, HttpServletResponse response) {
        var classe = switch (tipo) {
            case "agendamentos" -> Agendamentos.class;
            case "pessoas" -> Pessoas.class;
            case "veiculos" -> Veiculos.class;
            case "operacional" -> Operacional.class;
            default -> throw new IllegalArgumentException("Tipo de relatório inválido: " + tipo);
        };
        var dados = consulta.consultar(tipo, dataInicio, dataFim, classe);
        if (dados == null) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "A API não retornou o relatório.");
        model.addAttribute("dados", dados);
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        return "relatorio/fragmentos/painel-dados :: " + tipo;
    }
}
