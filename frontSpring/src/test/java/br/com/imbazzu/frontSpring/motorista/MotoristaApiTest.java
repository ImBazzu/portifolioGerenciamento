package br.com.imbazzu.frontSpring.motorista;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import java.util.UUID;
import java.time.LocalTime;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import br.com.imbazzu.frontSpring.autenticacao.core.porta.out.RetryComRefreshPorta;
import br.com.imbazzu.frontSpring.autenticacao.infraestrutura.httpConfig.RestClientProtegido;

class MotoristaApiTest {
    @Test
    void atualizaChegadaEMotoristaPorRequisicoesIndependentes() {
        var builder = RestClient.builder().baseUrl("http://localhost:8080/api");
        var server = MockRestServiceServer.bindTo(builder).build();
        var api = new MotoristaApi(new RestClientProtegido(builder.build()), new RetryComRefreshPorta() {
            public <T> T executar(Supplier<T> chamada) { return chamada.get(); }
        });
        var viagem = UUID.randomUUID();
        var motorista = UUID.randomUUID();
        var veiculo = UUID.randomUUID();
        server.expect(requestTo("http://localhost:8080/api/motoristas/veiculos/" + viagem + "/chegada"))
                .andExpect(method(HttpMethod.PATCH))
                .andExpect(content().json("{\"data\":\"2030-01-01\",\"horarioChegada\":\"07:15:00\"}"))
                .andRespond(withSuccess());
        server.expect(requestTo("http://localhost:8080/api/motoristas/veiculos/" + viagem + "/viagem"))
                .andExpect(method(HttpMethod.PATCH))
                .andExpect(content().json("{\"motoristaId\":\"" + motorista + "\",\"veiculoFrotaId\":\"" + veiculo + "\"}"))
                .andRespond(withSuccess());
        api.atualizarChegada(viagem, java.time.LocalDate.of(2030, 1, 1), LocalTime.of(7, 15));
        api.atualizarMotoristaVeiculo(viagem, motorista, veiculo);
        server.verify();
    }

    @Test
    void enviaHorarioDeChegadaAoAtribuirMotorista() {
        var builder = RestClient.builder().baseUrl("http://localhost:8080/api");
        var server = MockRestServiceServer.bindTo(builder).build();
        var api = new MotoristaApi(new RestClientProtegido(builder.build()), new RetryComRefreshPorta() {
            public <T> T executar(Supplier<T> chamada) { return chamada.get(); }
        });
        var motorista = UUID.randomUUID();
        var veiculo = UUID.randomUUID();
        server.expect(requestTo("http://localhost:8080/api/motoristas/veiculos/" + veiculo))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(content().json("{\"motoristaId\":\"" + motorista
                        + "\",\"horarioChegada\":\"06:45:00\"}"))
                .andRespond(withSuccess());

        api.atribuir(veiculo, motorista, LocalTime.of(6, 45));

        server.verify();
    }

    @Test
    void buscaAtribuicaoDaViagemIncluindoHorarioDeChegada() {
        var builder = RestClient.builder().baseUrl("http://localhost:8080/api");
        var server = MockRestServiceServer.bindTo(builder).build();
        var api = new MotoristaApi(new RestClientProtegido(builder.build()), new RetryComRefreshPorta() {
            public <T> T executar(Supplier<T> chamada) { return chamada.get(); }
        });
        var veiculo = UUID.randomUUID();
        var motorista = UUID.randomUUID();
        server.expect(requestTo("http://localhost:8080/api/motoristas/veiculos/" + veiculo
                        + "/atribuicao?data=2030-01-01"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"veiculoId":"%s","motoristaId":"%s","nome":"Ana","horarioChegada":"06:15:00"}
                        """.formatted(veiculo, motorista), MediaType.APPLICATION_JSON));

        var atribuicao = api.atribuicao(veiculo, java.time.LocalDate.of(2030, 1, 1));

        assertEquals(motorista, atribuicao.motoristaId());
        assertEquals(LocalTime.of(6, 15), atribuicao.horarioChegada());
        server.verify();
    }

    @Test
    void filtraEDesserializaPaginaEAtribuiMotorista() {
        var builder = RestClient.builder().baseUrl("http://localhost:8080/api");
        var server = MockRestServiceServer.bindTo(builder).build();
        var api = new MotoristaApi(new RestClientProtegido(builder.build()), new RetryComRefreshPorta() {
            public <T> T executar(Supplier<T> chamada) { return chamada.get(); }
        });
        var categoria = UUID.randomUUID();
        var motorista = UUID.randomUUID();
        var veiculo = UUID.randomUUID();
        server.expect(requestTo("http://localhost:8080/api/motoristas?nome=Ana&pagina=1&arquivados=false&categoria=" + categoria))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"content":[{"id":"%s","nome":"Ana","telefone":"11987654321",
                        "categoriaId":"%s","categoriaNome":"Noturno"}],"totalPages":2,"number":1}
                        """.formatted(motorista, categoria), MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://localhost:8080/api/motoristas/veiculos/" + veiculo))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(content().json("{\"motoristaId\":\"" + motorista + "\"}"))
                .andRespond(withSuccess());
        var resultado = api.buscar("Ana", categoria, 1);
        assertEquals("Ana", resultado.content().getFirst().nome());
        assertEquals(2, resultado.totalPages());
        api.atribuir(veiculo, motorista);
        server.verify();
    }
}
