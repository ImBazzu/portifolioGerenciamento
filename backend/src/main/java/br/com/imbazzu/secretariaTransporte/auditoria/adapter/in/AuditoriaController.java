package br.com.imbazzu.secretariaTransporte.auditoria.adapter.in;

import java.time.LocalDate;
import java.util.Set;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import br.com.imbazzu.secretariaTransporte.auditoria.application.AuditoriaPaginaResponse;
import br.com.imbazzu.secretariaTransporte.auditoria.application.AuditoriaService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/auditoria")
@RequiredArgsConstructor
public class AuditoriaController {

    private static final Set<String> TIPOS_ENTIDADE = Set.of("PESSOA", "AGENDAMENTO", "VIAGEM");

    private final AuditoriaService auditoria;

    @GetMapping
    public AuditoriaPaginaResponse pesquisar(
            @RequestParam(required = false) String entidadeTipo,
            @RequestParam(required = false) String usuario,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanho) {
        if (entidadeTipo != null && entidadeTipo.isBlank()) {
            entidadeTipo = null;
        }
        if (entidadeTipo != null && !TIPOS_ENTIDADE.contains(entidadeTipo)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tipo de entidade inválido.");
        }
        try {
            return auditoria.pesquisar(entidadeTipo, usuario, inicio, fim, pagina, tamanho);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }
    }
}
