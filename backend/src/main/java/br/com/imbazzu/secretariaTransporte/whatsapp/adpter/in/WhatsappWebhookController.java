package br.com.imbazzu.secretariaTransporte.whatsapp.adpter.in;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/webhooks/whatsapp")
public class WhatsappWebhookController {

    private final String tokenVerificacao;

    public WhatsappWebhookController(@Value("${whatsapp.webhook.verify-token:}") String tokenVerificacao) {
        this.tokenVerificacao = tokenVerificacao;
    }

    // Verificação da Meta: devolve hub.challenge em texto puro se o token conferir.
    @GetMapping(produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> verificar(
            @RequestParam(name = "hub.mode", required = false) String modo,
            @RequestParam(name = "hub.verify_token", required = false) String token,
            @RequestParam(name = "hub.challenge", required = false) String desafio) {
        if (!"subscribe".equals(modo) || desafio == null || !tokenValido(token)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(desafio);
    }

    // Eventos da Meta: precisa responder 200 rapidamente.
    @PostMapping
    public ResponseEntity<Void> receber(@RequestBody(required = false) String corpo) {
        return ResponseEntity.ok().build();
    }

    private boolean tokenValido(String token) {
        if (tokenVerificacao.isBlank() || token == null) {
            return false;
        }
        return MessageDigest.isEqual(
                tokenVerificacao.getBytes(StandardCharsets.UTF_8),
                token.getBytes(StandardCharsets.UTF_8));
    }
}
