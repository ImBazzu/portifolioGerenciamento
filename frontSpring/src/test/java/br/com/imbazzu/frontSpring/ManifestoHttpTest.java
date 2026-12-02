package br.com.imbazzu.frontSpring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ManifestoHttpTest {

    @LocalServerPort
    private int porta;

    @Test
    void manifestoPossuiTipoMimeProprioSemAlterarOutrosRecursos() throws Exception {
        try (HttpClient cliente = HttpClient.newHttpClient()) {
            HttpResponse<String> manifesto = requisitar(cliente, "/manifest.webmanifest");
            assertEquals(200, manifesto.statusCode());
            assertEquals("application/manifest+json", manifesto.headers().firstValue("Content-Type").orElse(""));

            HttpResponse<String> script = requisitar(cliente, "/service-worker.js");
            assertEquals(200, script.statusCode());
            assertEquals("text/javascript", script.headers().firstValue("Content-Type").orElse(""));
        }
    }

    private HttpResponse<String> requisitar(HttpClient cliente, String caminho) throws Exception {
        HttpRequest requisicao = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho))
                .GET().build();
        return cliente.send(requisicao, HttpResponse.BodyHandlers.ofString());
    }
}
