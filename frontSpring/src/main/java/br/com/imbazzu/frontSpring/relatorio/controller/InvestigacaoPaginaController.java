package br.com.imbazzu.frontSpring.relatorio.controller;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/relatorios/investigacao")
public class InvestigacaoPaginaController {
    private final InvestigacaoApi api;

    public InvestigacaoPaginaController(InvestigacaoApi api) {
        this.api = api;
    }

    @GetMapping("/pessoas")
    public String pessoas(@RequestParam(defaultValue = "") String nome,
            @RequestParam(required = false) UUID pessoa,
            @RequestParam(required = false) LocalDate inicio, @RequestParam(required = false) LocalDate fim,
            @RequestParam(defaultValue = "") String cidade, @RequestParam(defaultValue = "") String destino,
            @RequestParam(defaultValue = "TODOS") String situacao,
            @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "0") int pessoaPagina,
            Model model) {
        if (!List.of("TODOS", "ALOCADO", "PENDENTE").contains(situacao)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Situação inválida");
        }
        preencher(model, inicio, fim, cidade, destino);
        model.addAttribute("nome", nome);
        model.addAttribute("pessoaId", pessoa);
        model.addAttribute("situacao", situacao);
        model.addAttribute("relatorioSecao", "pessoas");
        if (valido(model, inicio, fim)) {
            model.addAttribute("pessoas", api.pessoas(nome, pessoaPagina));
            if (pessoa != null) {
                model.addAttribute("detalhe", api.pessoa(pessoa, new InvestigacaoApi.Filtros(inicio, fim, cidade, destino), situacao, pagina));
            }
        }
        return "relatorio/investigacao-pessoas";
    }

    @GetMapping("/motoristas")
    public String motoristas(@RequestParam(defaultValue = "") String nome,
            @RequestParam(required = false) UUID motorista,
            @RequestParam(defaultValue = "") String categoria,
            @RequestParam(required = false) LocalDate inicio, @RequestParam(required = false) LocalDate fim,
            @RequestParam(defaultValue = "") String cidade, @RequestParam(defaultValue = "") String destino,
            @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "0") int resumoPagina,
            @RequestParam(defaultValue = "0") int cidadePagina,
            Model model) {
        preencher(model, inicio, fim, cidade, destino);
        model.addAttribute("nome", nome);
        model.addAttribute("motoristaId", motorista);
        model.addAttribute("categoria", categoria);
        model.addAttribute("relatorioSecao", "motoristas");
        if (valido(model, inicio, fim)) {
            model.addAttribute("resultado", api.motoristas(nome, motorista, categoria,
                    new InvestigacaoApi.Filtros(inicio, fim, cidade, destino), pagina, resumoPagina, cidadePagina));
        }
        return "relatorio/investigacao-motoristas";
    }

    @GetMapping(value = "/motoristas/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> pdfMotorista(@RequestParam(required = false) UUID motorista,
            @RequestParam(defaultValue = "") String nome, @RequestParam(defaultValue = "") String categoria,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(defaultValue = "") String cidade, @RequestParam(defaultValue = "") String destino) {
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Data inicial posterior à data final");
        }

        var filtros = new InvestigacaoApi.Filtros(inicio, fim, cidade, destino);
        var primeiraPagina = api.motoristas(nome, motorista, categoria, filtros, 0, 0, 0, true);
        var veiculos = new ArrayList<>(primeiraPagina.veiculos().content());
        if (primeiraPagina.cidades() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "A API não retornou as rotas do relatório.");
        }
        var rotas = new ArrayList<>(primeiraPagina.cidades().content());

        for (int pagina = 1; pagina < primeiraPagina.veiculos().totalPages(); pagina++) {
            veiculos.addAll(api.motoristas(nome, motorista, categoria, filtros, pagina, 0, 0, true).veiculos().content());
        }
        for (int pagina = 1; pagina < primeiraPagina.cidades().totalPages(); pagina++) {
            var resultadoPagina = api.motoristas(nome, motorista, categoria, filtros, 0, 0, pagina, true);
            if (resultadoPagina.cidades() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "A API não retornou as rotas do relatório.");
            }
            rotas.addAll(resultadoPagina.cidades().content());
        }

        var nomeMotorista = motorista == null ? "Todos os motoristas" : primeiraPagina.porMotorista().content().stream()
                .findFirst().map(InvestigacaoApi.Motorista::nome).orElse(motorista.toString());
        var pdf = InvestigacaoMotoristaPdf.gerar(nomeMotorista, nome, categoria, filtros, veiculos, rotas);
        var arquivo = motorista == null ? "historico-motoristas.pdf" : "historico-motorista-" + motorista + ".pdf";
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(arquivo).build().toString())
                .body(pdf);
    }

    private void preencher(Model model, LocalDate inicio, LocalDate fim, String cidade, String destino) {
        model.addAttribute("pagina", "relatorios");
        model.addAttribute("inicio", inicio);
        model.addAttribute("fim", fim);
        model.addAttribute("cidade", cidade);
        model.addAttribute("destino", destino);
    }

    private boolean valido(Model model, LocalDate inicio, LocalDate fim) {
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            model.addAttribute("erro", "A data inicial não pode ser posterior à data final.");
            return false;
        }
        return true;
    }
}
