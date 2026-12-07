package br.com.imbazzu.frontSpring.relatorio.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RelatorioDadosController {
    private final RelatorioConsulta consulta;

    public RelatorioDadosController(RelatorioConsulta consulta) {
        this.consulta = consulta;
    }

    @GetMapping(value = "/api/relatorios/{tipo}", produces = MediaType.APPLICATION_JSON_VALUE)
    public String consultar(@PathVariable String tipo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return consulta.consultar(tipo, dataInicio, dataFim, String.class);
    }
}
