package br.com.imbazzu.frontSpring.frota;

import java.util.UUID;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/multas")
public class MultaPdfController {
    private final MultaApi api;
    private final MultaPdfService pdf;

    public MultaPdfController(MultaApi api, MultaPdfService pdf) {
        this.api = api;
        this.pdf = pdf;
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> gerar(@PathVariable UUID id) {
        var relatorio = api.relatorio(id);
        byte[] conteudo = pdf.gerar(relatorio);
        String placa = relatorio.multa().placa().replaceAll("[^A-Za-z0-9]", "");
        var disposicao = ContentDisposition.inline().filename("multa-" + placa + ".pdf").build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposicao.toString())
                .body(conteudo);
    }
}
