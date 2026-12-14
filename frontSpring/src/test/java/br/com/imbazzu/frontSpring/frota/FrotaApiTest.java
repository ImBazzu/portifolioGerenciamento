package br.com.imbazzu.frontSpring.frota;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.UUID;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import br.com.imbazzu.frontSpring.autenticacao.core.porta.out.RetryComRefreshPorta;
import br.com.imbazzu.frontSpring.autenticacao.infraestrutura.httpConfig.RestClientProtegido;

class FrotaApiTest {
    @Test
    void excluiObservacaoPeloVeiculoERegistro() {
        var builder = RestClient.builder().baseUrl("http://localhost:8080/api");
        var server = MockRestServiceServer.bindTo(builder).build();
        var api = new FrotaApi(new RestClientProtegido(builder.build()), new RetryComRefreshPorta() {
            public <T> T executar(Supplier<T> chamada) { return chamada.get(); }
        });
        var veiculo = UUID.randomUUID();
        var observacao = UUID.randomUUID();
        server.expect(requestTo("http://localhost:8080/api/frota/veiculos/" + veiculo + "/observacoes/" + observacao))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withSuccess());
        api.excluirObservacao(veiculo, observacao);
        server.verify();
    }

    @Test
    void buscaEDesserializaPaginaDeObservacoes() {
        var builder = RestClient.builder().baseUrl("http://localhost:8080/api");
        var server = MockRestServiceServer.bindTo(builder).build();
        var api = new FrotaApi(new RestClientProtegido(builder.build()), new RetryComRefreshPorta() {
            public <T> T executar(Supplier<T> chamada) { return chamada.get(); }
        });
        var veiculo = UUID.randomUUID();
        var observacao = UUID.randomUUID();
        server.expect(requestTo("http://localhost:8080/api/frota/veiculos/" + veiculo
                        + "/observacoes?pagina=1&tamanho=5&busca=%C3%B3leo%20%26%20pneus&inicio=2035-06-01"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"conteudo":[{"id":"%s","data":"2035-06-10","observacao":"Troca de pneus"}],
                         "paginaAtual":1,"tamanhoPagina":5,"totalElementos":6,"totalPaginas":2}
                        """.formatted(observacao), MediaType.APPLICATION_JSON));

        var pagina = api.observacoes(veiculo, 1, new FrotaApi.FiltrosObservacoes(
                "óleo & pneus", java.time.LocalDate.of(2035, 6, 1), null));
        assertEquals(2, pagina.totalPaginas());
        assertEquals(observacao, pagina.conteudo().getFirst().id());
        assertEquals("Troca de pneus", pagina.conteudo().getFirst().observacao());
        server.verify();
    }
}
