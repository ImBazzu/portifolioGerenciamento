package br.com.imbazzu.frontSpring.auditoria;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import br.com.imbazzu.frontSpring.autenticacao.core.porta.out.RetryComRefreshPorta;
import br.com.imbazzu.frontSpring.autenticacao.infraestrutura.httpConfig.RestClientProtegido;

@Service
public class AuditoriaApi {

    public record Evento(
            UUID id,
            String entidadeTipo,
            UUID entidadeId,
            String acao,
            String camposAlterados,
            LocalDateTime ocorridoEm,
            String usuarioNome,
            String pessoaCpf,
            LocalDate dataReferencia,
            String tipoVeiculoNome,
            String motoristaNome) {
    }

    public record Pagina<T>(List<T> content, int number, int totalPages, long totalElements) {
    }

    private final RestClient api;
    private final RetryComRefreshPorta retry;

    public AuditoriaApi(RestClientProtegido api, RetryComRefreshPorta retry) {
        this.api = api.get();
        this.retry = retry;
    }

    public Pagina<Evento> pesquisar(String entidadeTipo, String usuario, LocalDate inicio, LocalDate fim, int pagina) {
        var resultado = executar(() -> api.get().uri(uri -> {
            var builder = uri.path("/auditoria")
                    .queryParam("pagina", pagina)
                    .queryParam("tamanho", 20);
            if (entidadeTipo != null && !entidadeTipo.isBlank()) {
                builder.queryParam("entidadeTipo", entidadeTipo);
            }
            if (usuario != null && !usuario.isBlank()) {
                builder.queryParam("usuario", usuario.trim());
            }
            if (inicio != null) {
                builder.queryParam("inicio", inicio);
            }
            if (fim != null) {
                builder.queryParam("fim", fim);
            }
            return builder.build();
        }).retrieve().body(new ParameterizedTypeReference<Pagina<Evento>>() {
        }));
        if (resultado == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "A API não retornou o histórico de auditoria.");
        }
        return resultado;
    }

    private <T> T executar(Supplier<T> chamada) {
        return retry.executar(chamada);
    }
}
