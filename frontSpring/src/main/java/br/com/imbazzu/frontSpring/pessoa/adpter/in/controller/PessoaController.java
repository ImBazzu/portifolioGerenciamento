package br.com.imbazzu.frontSpring.pessoa.adpter.in.controller;

import java.util.UUID;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import java.util.Comparator;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestClientException;

import br.com.imbazzu.frontSpring.especificacao.core.porta.in.EspecificacaoApplicationPorta;
import br.com.imbazzu.frontSpring.especificacao.core.dto.EspecificacaoResponseDto;
import br.com.imbazzu.frontSpring.controller.dto.ResultadoPaginado;
import br.com.imbazzu.frontSpring.pessoa.core.dto.PessoaRequestDto;
import br.com.imbazzu.frontSpring.pessoa.core.dto.PessoaResponseDto;
import br.com.imbazzu.frontSpring.pessoa.core.excecoes.PessoaDuplicadaException;
import br.com.imbazzu.frontSpring.pessoa.core.excecoes.PessoaNaoEncontradaException;
import br.com.imbazzu.frontSpring.pessoa.core.porta.in.PessoaApplicationPorta;
import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.MensagemErroApi;
import io.github.wimdeblauwe.htmx.spring.boot.mvc.HxRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PatchMapping;
import jakarta.servlet.http.HttpServletResponse;

@Controller
@RequestMapping("pessoas")
public class PessoaController {
    private final PessoaApplicationPorta application;
    private final EspecificacaoApplicationPorta especificacaoApplication;
    private final ObjectMapper objectMapper;

    public PessoaController(PessoaApplicationPorta application, EspecificacaoApplicationPorta especificacaoApplication, ObjectMapper objectMapper) {
        this.application = application;
        this.especificacaoApplication = especificacaoApplication;
        this.objectMapper = objectMapper;
    }

    @GetMapping
    public String inicio(Model model) {
        model.addAttribute("pagina", "pessoas");
        return "paginas/pessoa/pessoa";
    }

    @HxRequest
    @GetMapping("/listar")
    public String listar(
            @RequestParam(defaultValue = "") String nome,
            @RequestParam(defaultValue = "false") boolean arquivadas,
            @RequestParam(required = false) UUID especificacaoId,
            @RequestParam(required = false) Boolean validada,
            @RequestParam(required = false) String filtroNome,
            @RequestParam(required = false) UUID filtroEspecificacaoId,
            @RequestParam(required = false) Boolean filtroValidada,
            @RequestParam(defaultValue = "0") int pagina,
            Model model) {
        return carregarLista(filtroNome != null ? filtroNome : nome, arquivadas,
                filtroEspecificacaoId != null ? filtroEspecificacaoId : especificacaoId,
                filtroValidada != null ? filtroValidada : validada, pagina, model);
    }

    private String carregarLista(String nome, boolean arquivadas, UUID especificacaoId,
                                Boolean validada, int pagina, Model model) {
        var resultado = consultarLista(nome, arquivadas, especificacaoId, validada, pagina);
        int ultimaPagina = Math.max(0, resultado.totalPaginas() - 1);
        if (pagina > ultimaPagina) {
            resultado = consultarLista(nome, arquivadas, especificacaoId, validada, ultimaPagina);
        }
        model.addAttribute("pessoas", resultado.conteudo());
        model.addAttribute("especificacoesFiltro", especificacoesParaFiltro());
        model.addAttribute("especificacaoId", especificacaoId);
        model.addAttribute("validada", validada);
        model.addAttribute("nome", nome);
        model.addAttribute("arquivadas", arquivadas);
        model.addAttribute("paginaAtual", resultado.paginaAtual());
        model.addAttribute("totalPaginas", resultado.totalPaginas());
        return arquivadas
                ? "paginas/pessoa/tabPessoasArquivadas :: tabPessoasArquivadas"
                : "paginas/pessoa/tabPessoasAtivas :: tabPessoasAtivas";
    }

    private ResultadoPaginado<PessoaResponseDto> consultarLista(
            String nome, boolean arquivadas, UUID especificacaoId, Boolean validada, int pagina) {
        return validada != null
                ? application.listarComFiltros(nome, especificacaoId, validada, arquivadas, pagina)
                : especificacaoId == null ? application.listar(nome, arquivadas, pagina)
                : application.listarPorEspecificacao(nome, especificacaoId, arquivadas, pagina);
    }

    private List<EspecificacaoResponseDto> especificacoesParaFiltro() {
        var todas = new ArrayList<EspecificacaoResponseDto>();
        for (boolean arquivada : new boolean[] {false, true}) {
            int pagina = 0;
            ResultadoPaginado<EspecificacaoResponseDto> resultado;
            do {
                resultado = especificacaoApplication.listar("", arquivada, pagina++);
                todas.addAll(resultado.conteudo());
            } while (pagina < resultado.totalPaginas());
        }
        todas.sort(Comparator.comparing(EspecificacaoResponseDto::nome, String.CASE_INSENSITIVE_ORDER));
        return todas;
    }

    @HxRequest
    @GetMapping("/abrirFormulario")
    public String formularioNovo(
            @RequestParam(defaultValue = "false") boolean contextoAgendamento,
            Model model) {
        var especificacaoPadrao = buscarEspecificacaoPadrao();
        model.addAttribute("id", null);
        model.addAttribute("pessoa", new PessoaRequestDto("", "",
                especificacaoPadrao == null ? null : especificacaoPadrao.id(), "", "", "", false));
        model.addAttribute("contextoAgendamento", contextoAgendamento);
        model.addAttribute("especificacaoSelecionadaLabel", especificacaoPadrao == null ? ""
                : especificacaoPadrao.nome() + " (" + especificacaoPadrao.prioridadeNome() + ")");
        model.addAttribute("especificacaoPadraoIndisponivel", especificacaoPadrao == null);
        return "paginas/pessoa/formPessoa :: formPessoa";
    }

    private EspecificacaoResponseDto buscarEspecificacaoPadrao() {
        int pagina = 0;
        ResultadoPaginado<EspecificacaoResponseDto> resultado;
        do {
            resultado = especificacaoApplication.listar("Padrão", false, pagina++);
            var encontrada = resultado.conteudo().stream()
                    .filter(especificacao -> "Padrão".equalsIgnoreCase(especificacao.nome()))
                    .findFirst();
            if (encontrada.isPresent()) return encontrada.get();
        } while (pagina < resultado.totalPaginas());
        return null;
    }

    @HxRequest
    @GetMapping("/abrirFormulario/{id}")
    public String formularioEdicao(@PathVariable UUID id, Model model, @RequestParam(defaultValue  = "false") boolean contextoAgendamento) {
        var pessoa = application.buscar(id);
        if (pessoa.validada()) {
            model.addAttribute("pessoa", pessoa);
            return "paginas/pessoa/detalhesPessoa :: detalhesPessoa";
        }
        model.addAttribute("id", id);
        model.addAttribute("contextoAgendamento", contextoAgendamento);
        model.addAttribute("especificacaoSelecionadaLabel",
                pessoa.especificacaoNome() + " (" + pessoa.especificacaoPrioridade() + ")");
        model.addAttribute("pessoa", new PessoaRequestDto(
                pessoa.nome(), pessoa.observacao(), pessoa.especificacaoId(),
                pessoa.endereco(), pessoa.cpf(), pessoa.telefone(), pessoa.buscarNaResidencia()));
        return "paginas/pessoa/formPessoa :: formPessoa";
    }

    @HxRequest
    @GetMapping("/{id}/detalhes")
    public String detalhes(@PathVariable UUID id, Model model) {
        model.addAttribute("pessoa", application.buscar(id));
        return "paginas/pessoa/detalhesPessoa :: detalhesPessoa";
    }

    @HxRequest
    @GetMapping("/{id}/detalhes/arquivado")
    public String detalhesArquivado(@PathVariable UUID id,
                                    @RequestParam(defaultValue = "") String nome,
                                    @RequestParam(required = false) UUID especificacaoId,
                                    @RequestParam(required = false) Boolean validada,
                                    @RequestParam(defaultValue = "0") int pagina, Model model) {
        model.addAttribute("arquivado", true);
        model.addAttribute("nome", nome);
        model.addAttribute("especificacaoId", especificacaoId);
        model.addAttribute("validada", validada);
        model.addAttribute("paginaAtual", pagina);
        model.addAttribute("pessoa", application.buscarArquivado(id));
        return "paginas/pessoa/detalhesPessoa :: detalhesPessoa";
    }

    @HxRequest
    @PostMapping
    public String salvar(
            @Valid @ModelAttribute("pessoa") PessoaRequestDto pessoa,
            BindingResult result,
            @RequestParam(defaultValue = "false") boolean contextoAgendamento,
            @RequestParam(defaultValue = "") String termoEspecificacao,
            @RequestParam(defaultValue = "") String filtroNome,
            @RequestParam(required = false) UUID filtroEspecificacaoId,
            @RequestParam(required = false) Boolean filtroValidada,
            @RequestParam(defaultValue = "0") int paginaLista,
            Model model,
            HttpServletResponse response) throws JsonProcessingException {
        
        model.addAttribute("id", null);
        model.addAttribute("contextoAgendamento", contextoAgendamento);
        model.addAttribute("especificacaoSelecionadaLabel", termoEspecificacao);

        if (result.hasErrors()) {
            return "paginas/pessoa/formPessoa :: formPessoa";
        }
        
        var pessoaNormalizada = pessoa.comDocumentosNormalizados();
        UUID id;
        try {
            id = application.salvar(pessoaNormalizada);
        } catch (PessoaDuplicadaException e) {
            result.rejectValue("cpf", "duplicado", e.getMessage());
            return "paginas/pessoa/formPessoa :: formPessoa";
        } catch (Exception e) {
            model.addAttribute("erroGlobal", e.getMessage() != null ? e.getMessage() : "Ocorreu um erro inesperado.");
            return "paginas/pessoa/formPessoa :: formPessoa";
        }
        if (contextoAgendamento) {
            var eventos = Map.of(
                    "atualizar-pessoas", Map.of(),
                    "pessoa-criada", Map.of(
                            "id", id,
                            "nome", pessoa.nome(),
                            "especificacaoId", pessoa.especificacaoId(),
                            "cpf", pessoaNormalizada.cpf(),
                            "telefone", pessoaNormalizada.telefone(),
                            "especificacao", termoEspecificacao,
                            "residencia", pessoa.buscarNaResidencia()));
            response.setHeader("HX-Trigger-After-Settle", objectMapper.writeValueAsString(eventos));
            return "layout/vazio :: vazio";
        }
        return atualizarListaAposSalvar(filtroNome, filtroEspecificacaoId, filtroValidada, paginaLista, model);
    }

    @HxRequest
    @PutMapping("/{id}")
    public String editar(
            @PathVariable UUID id,
            @Valid @ModelAttribute("pessoa") PessoaRequestDto pessoa,
            BindingResult result,
            @RequestParam(defaultValue = "false") boolean contextoAgendamento,
            @RequestParam(defaultValue = "") String termoEspecificacao,
            @RequestParam(defaultValue = "") String filtroNome,
            @RequestParam(required = false) UUID filtroEspecificacaoId,
            @RequestParam(required = false) Boolean filtroValidada,
            @RequestParam(defaultValue = "0") int paginaLista,
            Model model,
            HttpServletResponse response) {
        
        model.addAttribute("id", id);
        model.addAttribute("contextoAgendamento", contextoAgendamento);
        model.addAttribute("especificacaoSelecionadaLabel", termoEspecificacao);

        if (result.hasErrors()) {
            return "paginas/pessoa/formPessoa :: formPessoa";
        }
        
        try {
            application.editar(id, pessoa.comDocumentosNormalizados());
        } catch (PessoaDuplicadaException e) {
            result.rejectValue("cpf", "duplicado", e.getMessage());
            return "paginas/pessoa/formPessoa :: formPessoa";
        } catch (RestClientResponseException e) {
            model.addAttribute("erroGlobal", new MensagemErroApi(objectMapper).de(e));
            return "paginas/pessoa/formPessoa :: formPessoa";
        } catch (Exception e) {
            model.addAttribute("erroGlobal", e.getMessage() != null ? e.getMessage() : "Ocorreu um erro inesperado.");
            return "paginas/pessoa/formPessoa :: formPessoa";
        }
        if (contextoAgendamento) {
            response.setHeader("HX-Refresh", "true");
            return "layout/vazio :: vazio";
        }
        return atualizarListaAposSalvar(filtroNome, filtroEspecificacaoId, filtroValidada, paginaLista, model);
    }

    private String atualizarListaAposSalvar(String nome, UUID especificacaoId, Boolean validada,
                                            int pagina, Model model) {
        try {
            carregarLista(nome, false, especificacaoId, validada, pagina, model);
            return "paginas/pessoa/tabPessoasAtivas :: atualizacaoLista";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", "Pessoa salva, mas não foi possível atualizar a lista. Recarregue a página.");
            return "paginas/pessoa/formPessoa :: erroAtualizacao";
        }
    }
    @HxRequest
    @DeleteMapping("/{id}")
    public String deletar(@PathVariable UUID id,
            @RequestParam(defaultValue = "false") boolean arquivado,
            @RequestParam(defaultValue = "") String nome,
            @RequestParam(required = false) UUID especificacaoId,
            @RequestParam(required = false) Boolean validada,
            @RequestParam(defaultValue = "0") int pagina, Model model, HttpServletResponse response) {
        try {
            application.deletar(id);
            response.setHeader("HX-Trigger-After-Settle", "atualizar-pessoas");
            return "layout/vazio :: vazio";
        } catch (RestClientResponseException e) {
            model.addAttribute("erroGlobal", new MensagemErroApi(objectMapper).de(e));
            model.addAttribute("arquivado", arquivado);
            model.addAttribute("nome", nome);
            model.addAttribute("especificacaoId", especificacaoId);
            model.addAttribute("validada", validada);
            model.addAttribute("paginaAtual", pagina);
            model.addAttribute("pessoa", arquivado ? application.buscarArquivado(id) : application.buscar(id));
            return "paginas/pessoa/detalhesPessoa :: detalhesPessoa";
        }
    }

    @HxRequest
    @PatchMapping("/{id}/arquivar")
    public String arquivar(@PathVariable UUID id,
            @RequestParam(defaultValue = "") String filtroNome,
            @RequestParam(required = false) UUID filtroEspecificacaoId,
            @RequestParam(required = false) Boolean filtroValidada,
            @RequestParam(defaultValue = "0") int paginaLista, Model model) {
        try {
            application.arquivar(id);
        } catch (RestClientResponseException e) {
            try {
                model.addAttribute("pessoa", application.buscar(id));
                model.addAttribute("erroGlobal", new MensagemErroApi(objectMapper).de(e));
                return "paginas/pessoa/detalhesPessoa :: detalhesPessoa";
            } catch (RestClientException | PessoaNaoEncontradaException consulta) {
                model.addAttribute("erroAtualizacao", new MensagemErroApi(objectMapper).de(e)
                        + " Não foi possível atualizar os detalhes. Recarregue a página.");
                return "paginas/pessoa/formPessoa :: erroAtualizacao";
            }
        } catch (PessoaNaoEncontradaException e) {
            model.addAttribute("erroAtualizacao", "Pessoa não encontrada. Recarregue a página.");
            return "paginas/pessoa/formPessoa :: erroAtualizacao";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", "Não foi possível confirmar o arquivamento. Recarregue a página antes de tentar novamente.");
            return "paginas/pessoa/formPessoa :: erroAtualizacao";
        }
        try {
            carregarLista(filtroNome, false, filtroEspecificacaoId, filtroValidada, paginaLista, model);
            return "paginas/pessoa/tabPessoasAtivas :: atualizacaoLista";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", "Pessoa arquivada, mas não foi possível atualizar a lista. Recarregue a página.");
            return "paginas/pessoa/formPessoa :: erroAtualizacao";
        }
    }

    @HxRequest
    @PatchMapping("/{id}/desarquivar")
    public String desarquivar(@PathVariable UUID id,
            @RequestParam(defaultValue = "") String filtroNome,
            @RequestParam(required = false) UUID filtroEspecificacaoId,
            @RequestParam(required = false) Boolean filtroValidada,
            @RequestParam(defaultValue = "0") int paginaLista,
            @RequestParam(defaultValue = "") String nome,
            @RequestParam(required = false) UUID especificacaoId,
            @RequestParam(required = false) Boolean validada,
            @RequestParam(defaultValue = "0") int paginaArquivadas,
            @RequestParam(defaultValue = "false") boolean origemArquivadas, Model model) {
        try {
            application.desarquivar(id);
        } catch (RestClientResponseException e) {
            try {
                model.addAttribute("erroGlobal", new MensagemErroApi(objectMapper).de(e));
                if (origemArquivadas) {
                    return carregarLista(nome, true, especificacaoId, validada, paginaArquivadas, model);
                }
                model.addAttribute("pessoa", application.buscarArquivado(id));
                model.addAttribute("arquivado", true);
                model.addAttribute("nome", nome);
                model.addAttribute("especificacaoId", especificacaoId);
                model.addAttribute("validada", validada);
                model.addAttribute("paginaAtual", paginaArquivadas);
                return "paginas/pessoa/detalhesPessoa :: detalhesPessoa";
            } catch (RestClientException | PessoaNaoEncontradaException consulta) {
                model.addAttribute("erroAtualizacao", new MensagemErroApi(objectMapper).de(e)
                        + " Não foi possível atualizar os dados. Recarregue a página.");
                return "paginas/pessoa/formPessoa :: erroAtualizacao";
            }
        } catch (PessoaNaoEncontradaException e) {
            model.addAttribute("erroAtualizacao", "Pessoa não encontrada. Recarregue a página.");
            return "paginas/pessoa/formPessoa :: erroAtualizacao";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", "Não foi possível confirmar a restauração. Recarregue a página antes de tentar novamente.");
            return "paginas/pessoa/formPessoa :: erroAtualizacao";
        }
        try {
            if (origemArquivadas) {
                carregarLista(nome, true, especificacaoId, validada, paginaArquivadas, model);
                for (String atributo : List.of("pessoas", "nome", "especificacaoId", "validada", "paginaAtual", "totalPaginas")) {
                    model.addAttribute(atributo + "Arquivadas", model.asMap().get(atributo));
                }
            }
            carregarLista(filtroNome, false, filtroEspecificacaoId, filtroValidada, paginaLista, model);
            return origemArquivadas ? "paginas/pessoa/tabPessoasArquivadas :: restauracaoSucesso"
                    : "paginas/pessoa/tabPessoasAtivas :: atualizacaoLista";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", "Pessoa restaurada, mas não foi possível atualizar as listas. Recarregue a página.");
            return "paginas/pessoa/formPessoa :: erroAtualizacao";
        }
    }

    @HxRequest
    @PatchMapping("/{id}/validar")
    public String validar(@PathVariable UUID id,
            @RequestParam(defaultValue = "") String filtroNome,
            @RequestParam(required = false) UUID filtroEspecificacaoId,
            @RequestParam(required = false) Boolean filtroValidada,
            @RequestParam(defaultValue = "0") int paginaLista, Model model) {
        application.validar(id);
        try {
            model.addAttribute("pessoa", application.buscar(id));
            carregarLista(filtroNome, false, filtroEspecificacaoId, filtroValidada, paginaLista, model);
            return "paginas/pessoa/detalhesPessoa :: detalhesAtualizados";
        } catch (RestClientException | PessoaNaoEncontradaException e) {
            model.addAttribute("erroAtualizacao", "Pessoa validada, mas não foi possível atualizar os dados. Recarregue a página.");
            return "paginas/pessoa/formPessoa :: erroAtualizacao";
        }
    }

    @HxRequest
    @PatchMapping("/{id}/retirar-validacao")
    public String retirarValidacao(@PathVariable UUID id,
            @RequestParam(defaultValue = "false") boolean arquivado,
            @RequestParam(defaultValue = "") String nome,
            @RequestParam(required = false) UUID especificacaoId,
            @RequestParam(required = false) Boolean validada,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "") String filtroNome,
            @RequestParam(required = false) UUID filtroEspecificacaoId,
            @RequestParam(required = false) Boolean filtroValidada,
            @RequestParam(defaultValue = "0") int paginaLista, Model model) {
        application.retirarValidacao(id);
        try {
            model.addAttribute("pessoa", arquivado ? application.buscarArquivado(id) : application.buscar(id));
            if (!arquivado) {
                carregarLista(filtroNome, false, filtroEspecificacaoId, filtroValidada, paginaLista, model);
                return "paginas/pessoa/detalhesPessoa :: detalhesAtualizados";
            }
            model.addAttribute("arquivado", true);
            model.addAttribute("nome", nome);
            model.addAttribute("especificacaoId", especificacaoId);
            model.addAttribute("validada", validada);
            model.addAttribute("paginaAtual", pagina);
            return "paginas/pessoa/detalhesPessoa :: detalhesPessoa";
        } catch (RestClientException | PessoaNaoEncontradaException e) {
            model.addAttribute("erroAtualizacao", "Validação retirada, mas não foi possível atualizar os dados. Recarregue a página.");
            return "paginas/pessoa/formPessoa :: erroAtualizacao";
        }
    }

    @HxRequest
    @GetMapping("/limpar-modal")
    public String limparModal() {
        return "layout/vazio :: vazio";
    }

    @HxRequest
    @GetMapping("/buscar-especificacoes")
    public String buscarEspecificacoes(
            @RequestParam(name = "termoEspecificacao", defaultValue = "") String termo,
            Model model) {
        var termoLimpo = termo.strip();
        var especificacoes = termoLimpo.length() < 2
                ? List.<EspecificacaoResponseDto>of()
                : especificacaoApplication.listar(termoLimpo, false, 0).conteudo();
        model.addAttribute("especificacoes", especificacoes);
        return "paginas/pessoa/resultados-especificacoes :: resultados";
    }

    @HxRequest
    @GetMapping("/catalogo-especificacoes")
    public String catalogoEspecificacoes(
            @RequestParam(name = "nomeCatalogo", defaultValue = "") String nome,
            @RequestParam(defaultValue = "0") int pagina,
            Model model) {
        if (pagina < 0) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "Página inválida.");
        }
        model.addAttribute("resultado", especificacaoApplication.listar(nome.strip(), false, pagina));
        return "paginas/pessoa/catalogo-especificacoes :: resultados";
    }

}
