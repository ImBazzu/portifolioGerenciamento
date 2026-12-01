package br.com.imbazzu.frontSpring.auditoria;

import java.time.LocalDate;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/auditoria")
public class AuditoriaPaginaController {

    private static final Set<String> TIPOS_ENTIDADE = Set.of("PESSOA", "AGENDAMENTO", "VIAGEM");

    private final AuditoriaApi api;

    public AuditoriaPaginaController(AuditoriaApi api) {
        this.api = api;
    }

    @GetMapping
    public String inicio(
            @RequestParam(required = false) String entidadeTipo,
            @RequestParam(defaultValue = "") String usuario,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(defaultValue = "0") int pagina,
            Model model) {
        if (entidadeTipo != null && entidadeTipo.isBlank()) {
            entidadeTipo = null;
        }
        if (entidadeTipo != null && !TIPOS_ENTIDADE.contains(entidadeTipo)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tipo de entidade inválido.");
        }
        if (pagina < 0 || (inicio != null && fim != null && fim.isBefore(inicio))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Filtros de auditoria inválidos.");
        }
        model.addAttribute("pagina", "auditoria");
        model.addAttribute("entidadeTipo", entidadeTipo);
        model.addAttribute("usuario", usuario);
        model.addAttribute("inicio", inicio);
        model.addAttribute("fim", fim);
        model.addAttribute("resultado", api.pesquisar(entidadeTipo, usuario, inicio, fim, pagina));
        return "auditoria/inicio";
    }
}
