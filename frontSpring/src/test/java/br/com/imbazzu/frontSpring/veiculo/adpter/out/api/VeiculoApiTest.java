package br.com.imbazzu.frontSpring.veiculo.adpter.out.api;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import br.com.imbazzu.frontSpring.autenticacao.adapter.out.retry.RetryComRefresh;
import br.com.imbazzu.frontSpring.autenticacao.core.exception.TokenInvalidadoException;
import br.com.imbazzu.frontSpring.autenticacao.core.porta.in.LoginApplicationPorta;
import br.com.imbazzu.frontSpring.autenticacao.infraestrutura.httpConfig.RestClientProtegido;

class VeiculoApiTest {
    @Test
    void arquivarRenovaSessaoQuandoApiRetornaNaoAutorizado() {
        var id = UUID.randomUUID();
        var builder = RestClient.builder().baseUrl("http://localhost:8080")
                .defaultStatusHandler(status -> status.isSameCodeAs(HttpStatus.UNAUTHORIZED),
                        (request, response) -> { throw new TokenInvalidadoException(); });
        var server = MockRestServiceServer.bindTo(builder).build();
        var login = mock(LoginApplicationPorta.class);
        var api = new VeiculoApi(new RestClientProtegido(builder.build()), new RetryComRefresh(login));
        String url = "http://localhost:8080/veiculo/" + id + "/arquivar";
        server.expect(requestTo(url)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        server.expect(requestTo(url)).andRespond(withStatus(HttpStatus.NO_CONTENT));

        api.arquivar(id);

        verify(login).refresh();
        server.verify();
    }
}
