package br.com.imbazzu.frontSpring.relatorio.controller;

import java.time.LocalDate;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import br.com.imbazzu.frontSpring.autenticacao.core.porta.out.RetryComRefreshPorta;
import br.com.imbazzu.frontSpring.autenticacao.infraestrutura.httpConfig.RestClientProtegido;

@Service
public class RelatorioConsulta {
    private static final Set<String> TIPOS = Set.of("agendamentos", "pessoas", "veiculos", "operacional");
    private final RestClient api;
    private final RetryComRefreshPorta retry;

    public RelatorioConsulta(RestClientProtegido api, RetryComRefreshPorta retry) {
        this.api = api.get();
        this.retry = retry;
    }

    public <T> T consultar(String tipo, LocalDate inicio, LocalDate fim, Class<T> resposta) {
        if (!TIPOS.contains(tipo)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Data inicial posterior à data final");
        }
        return retry.executar(() -> api.get().uri(builder -> {
            var uri = builder.path("/relatorios/{tipo}");
            if (inicio != null) uri.queryParam("dataInicio", inicio);
            if (fim != null) uri.queryParam("dataFim", fim);
            return uri.build(tipo);
        }).retrieve().body(resposta));
    }
}
