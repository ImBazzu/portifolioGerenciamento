package br.com.imbazzu.frontSpring.especificacao.adpter.in.controller;

import java.util.UUID;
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

import br.com.imbazzu.frontSpring.especificacao.core.dto.EspecificacaoRequestDto;
import br.com.imbazzu.frontSpring.especificacao.core.excecoes.EspecificacaoDuplicadaException;
import br.com.imbazzu.frontSpring.especificacao.core.excecoes.EspecificacaoNaoEncontradaException;
import br.com.imbazzu.frontSpring.especificacao.core.porta.in.EspecificacaoApplicationPorta;
import br.com.imbazzu.frontSpring.prioridade.PrioridadeApi;
import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.MensagemErroApi;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestClientException;
import io.github.wimdeblauwe.htmx.spring.boot.mvc.HxRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PatchMapping;
import jakarta.servlet.http.HttpServletResponse;

@Controller
@RequestMapping("especificacoes")
public class EspecificacaoController {
    private final EspecificacaoApplicationPorta application;
    private final PrioridadeApi prioridades;
    private final MensagemErroApi mensagemErro;

    public EspecificacaoController(EspecificacaoApplicationPorta application, PrioridadeApi prioridades, MensagemErroApi mensagemErro) {
        this.application = application;
        this.prioridades = prioridades;
        this.mensagemErro = mensagemErro;
    }

    @GetMapping
    public String inicio(Model model) {
        model.addAttribute("pagina", "especificacoes");
        return "paginas/especificacao/especificacao";
    }

    @HxRequest
    @GetMapping("/listar")
    public String listar(
            @RequestParam(defaultValue = "") String nome,
            @RequestParam(required = false) String filtroNome,
            @RequestParam(required = false) String nomeArquivadas,
            @RequestParam(defaultValue = "false") boolean arquivadas,
            @RequestParam(defaultValue = "0") int pagina,
            Model model) {
        if (arquivadas && nomeArquivadas != null) {
            nome = nomeArquivadas;
        } else if (filtroNome != null) {
            nome = filtroNome;
        }
        return carregarLista(nome, arquivadas, pagina, model);
    }

    private String carregarLista(String nome, boolean arquivadas, int pagina, Model model) {
        var resultado = application.listar(nome, arquivadas, pagina);
        int ultimaPagina = Math.max(0, resultado.totalPaginas() - 1);
        if (pagina > ultimaPagina) {
            resultado = application.listar(nome, arquivadas, ultimaPagina);
        }
        if (arquivadas) {
            model.addAttribute("especificacoesArquivadas", resultado.conteudo());
            model.addAttribute("nomeArquivadas", nome);
            model.addAttribute("paginaArquivadas", resultado.paginaAtual());
            model.addAttribute("totalPaginasArquivadas", resultado.totalPaginas());
            return "paginas/especificacao/tabEspecificacoesArquivadas :: tabEspecificacoesArquivadas";
        }
        model.addAttribute("especificacoes", resultado.conteudo());
        model.addAttribute("nome", nome);
        model.addAttribute("arquivadas", arquivadas);
        model.addAttribute("paginaAtual", resultado.paginaAtual());
        model.addAttribute("totalPaginas", resultado.totalPaginas());
        return "paginas/especificacao/tabEspecificacoesAtivas :: tabEspecificacoesAtivas";
    }

    @HxRequest
    @GetMapping("/abrirFormulario")
    public String formularioNovo(Model model) {
        model.addAttribute("id", null);
        model.addAttribute("especificacao", new EspecificacaoRequestDto("", null, ""));
        model.addAttribute("prioridades", prioridades.listar());
        return "paginas/especificacao/formEspecificacao :: formEspecificacao";
    }

    @HxRequest
    @GetMapping("/abrirFormulario/{id}")
    public String formularioEdicao(@PathVariable UUID id, Model model) {
        var especificacao = application.buscar(id);
        model.addAttribute("id", id);
        model.addAttribute("prioridades", prioridades.listar());
        model.addAttribute("especificacao", new EspecificacaoRequestDto(
                especificacao.nome(), especificacao.prioridade(), especificacao.observacao()));
        return "paginas/especificacao/formEspecificacao :: formEspecificacao";
    }

    @HxRequest
    @GetMapping("/{id}/detalhes")
    public String detalhes(@PathVariable UUID id, Model model) {
        model.addAttribute("especificacao", application.buscar(id));
        return "paginas/especificacao/detalhesEspecificacao :: detalhesEspecificacao";
    }

    @HxRequest
    @GetMapping("/{id}/detalhes/arquivado")
    public String detalhesArquivado(@PathVariable UUID id,
                                    @RequestParam(defaultValue = "") String nome,
                                    @RequestParam(defaultValue = "0") int pagina, Model model) {
        model.addAttribute("arquivado", true);
        model.addAttribute("nome", nome);
        model.addAttribute("paginaAtual", pagina);
        model.addAttribute("especificacao", application.buscarArquivado(id));
        return "paginas/especificacao/detalhesEspecificacao :: detalhesEspecificacao";
    }

    @HxRequest
    @PostMapping
    public String salvar(
            @Valid @ModelAttribute("especificacao") EspecificacaoRequestDto especificacao,
            BindingResult result,
            @RequestParam(defaultValue = "") String filtroNome,
            @RequestParam(defaultValue = "0") int paginaLista,
            Model model) {
        
        model.addAttribute("id", null);
        model.addAttribute("prioridades", prioridades.listar());

        if (result.hasErrors()) {
            return "paginas/especificacao/formEspecificacao :: formEspecificacao";
        }
        
        try {
            application.salvar(especificacao);
        } catch (EspecificacaoDuplicadaException e) {
            result.rejectValue("nome", "duplicado", e.getMessage());
            return "paginas/especificacao/formEspecificacao :: formEspecificacao";
        } catch (Exception e) {
            model.addAttribute("erroGlobal", e.getMessage() != null ? e.getMessage() : "Ocorreu um erro inesperado.");
            return "paginas/especificacao/formEspecificacao :: formEspecificacao";
        }
        return atualizarListaAposSalvar(filtroNome, paginaLista, model);
    }

    @HxRequest
    @PutMapping("/{id}")
    public String editar(
            @PathVariable UUID id,
            @Valid @ModelAttribute("especificacao") EspecificacaoRequestDto especificacao,
            BindingResult result,
            @RequestParam(defaultValue = "") String filtroNome,
            @RequestParam(defaultValue = "0") int paginaLista,
            Model model) {
        
        model.addAttribute("id", id);
        model.addAttribute("prioridades", prioridades.listar());

        if (result.hasErrors()) {
            return "paginas/especificacao/formEspecificacao :: formEspecificacao";
        }
        
        try {
            application.editar(id, especificacao);
        } catch (EspecificacaoDuplicadaException e) {
            result.rejectValue("nome", "duplicado", e.getMessage());
            return "paginas/especificacao/formEspecificacao :: formEspecificacao";
        } catch (Exception e) {
            model.addAttribute("erroGlobal", e.getMessage() != null ? e.getMessage() : "Ocorreu um erro inesperado.");
            return "paginas/especificacao/formEspecificacao :: formEspecificacao";
        }
        return atualizarListaAposSalvar(filtroNome, paginaLista, model);
    }

    private String atualizarListaAposSalvar(String nome, int pagina, Model model) {
        try {
            carregarLista(nome, false, pagina, model);
            return "paginas/especificacao/tabEspecificacoesAtivas :: atualizacaoLista";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", "Especificação salva, mas não foi possível atualizar a lista. Recarregue a página.");
            return "paginas/especificacao/formEspecificacao :: erroAtualizacao";
        }
    }

    @HxRequest
    @PatchMapping("/{id}/arquivar")
    public String arquivar(@PathVariable UUID id,
                           @RequestParam(defaultValue = "") String filtroNome,
                           @RequestParam(defaultValue = "0") int paginaLista,
                           Model model) {
        try {
            application.arquivar(id);
        } catch (RestClientResponseException e) {
            try {
                model.addAttribute("erroGlobal", mensagemErro.de(e));
                model.addAttribute("especificacao", application.buscar(id));
                return "paginas/especificacao/detalhesEspecificacao :: detalhesEspecificacao";
            } catch (RestClientException | EspecificacaoNaoEncontradaException consulta) {
                model.addAttribute("erroAtualizacao", mensagemErro.de(e) + " Não foi possível atualizar os detalhes. Recarregue a página.");
                return "paginas/especificacao/formEspecificacao :: erroAtualizacao";
            }
        } catch (EspecificacaoNaoEncontradaException e) {
            model.addAttribute("erroAtualizacao", "Especificação não encontrada. Recarregue a página.");
            return "paginas/especificacao/formEspecificacao :: erroAtualizacao";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", "Não foi possível confirmar o arquivamento. Recarregue a página antes de tentar novamente.");
            return "paginas/especificacao/formEspecificacao :: erroAtualizacao";
        }
        try {
            carregarLista(filtroNome, false, paginaLista, model);
            return "paginas/especificacao/tabEspecificacoesAtivas :: atualizacaoLista";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", "Especificação arquivada, mas não foi possível atualizar a lista. Recarregue a página.");
            return "paginas/especificacao/formEspecificacao :: erroAtualizacao";
        }
    }

    @HxRequest
    @PatchMapping("/{id}/desarquivar")
    public String desarquivar(@PathVariable UUID id,
                              @RequestParam(defaultValue = "") String filtroNome,
                              @RequestParam(defaultValue = "0") int paginaLista,
                              @RequestParam(defaultValue = "") String nomeArquivadas,
                              @RequestParam(defaultValue = "0") int paginaArquivadas,
                              @RequestParam(defaultValue = "false") boolean origemArquivadas,
                              Model model) {
        try {
            application.desarquivar(id);
        } catch (RestClientResponseException e) {
            model.addAttribute("erroGlobal", mensagemErro.de(e));
            try {
                if (origemArquivadas) {
                    return carregarLista(nomeArquivadas, true, paginaArquivadas, model);
                }
                model.addAttribute("especificacao", application.buscarArquivado(id));
                model.addAttribute("arquivado", true);
                model.addAttribute("nome", nomeArquivadas);
                model.addAttribute("paginaAtual", paginaArquivadas);
                return "paginas/especificacao/detalhesEspecificacao :: detalhesEspecificacao";
            } catch (RestClientException | EspecificacaoNaoEncontradaException consulta) {
                model.addAttribute("erroAtualizacao", mensagemErro.de(e) + " Não foi possível atualizar a lista. Recarregue a página.");
                return "paginas/especificacao/formEspecificacao :: erroAtualizacao";
            }
        } catch (EspecificacaoNaoEncontradaException e) {
            model.addAttribute("erroAtualizacao", "Especificação não encontrada. Recarregue a página.");
            return "paginas/especificacao/formEspecificacao :: erroAtualizacao";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", "Não foi possível confirmar a restauração. Recarregue a página antes de tentar novamente.");
            return "paginas/especificacao/formEspecificacao :: erroAtualizacao";
        }
        try {
            if (origemArquivadas) {
                carregarLista(nomeArquivadas, true, paginaArquivadas, model);
            }
            carregarLista(filtroNome, false, paginaLista, model);
            return origemArquivadas
                    ? "paginas/especificacao/tabEspecificacoesArquivadas :: restauracaoSucesso"
                    : "paginas/especificacao/tabEspecificacoesAtivas :: atualizacaoLista";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", "Especificação restaurada, mas não foi possível atualizar as listas. Recarregue a página.");
            return "paginas/especificacao/formEspecificacao :: erroAtualizacao";
        }
    }

    @HxRequest
    @DeleteMapping("/{id}")
    public String excluir(@PathVariable UUID id,
                          @RequestParam(defaultValue = "") String nome,
                          @RequestParam(defaultValue = "0") int pagina,
                          Model model, HttpServletResponse response) {
        var especificacao = application.buscarArquivado(id);
        try {
            application.excluir(id);
            response.setHeader("HX-Trigger-After-Settle", "atualizar-especificacoes");
            return "layout/vazio :: vazio";
        } catch (RestClientResponseException e) {
            model.addAttribute("arquivado", true);
            model.addAttribute("nome", nome);
            model.addAttribute("paginaAtual", pagina);
            model.addAttribute("especificacao", especificacao);
            model.addAttribute("erroGlobal", mensagemErro.de(e));
            return "paginas/especificacao/detalhesEspecificacao :: detalhesEspecificacao";
        }
    }

    @HxRequest
    @GetMapping("/limpar-modal")
    public String limparModal() {
        return "layout/vazio :: vazio";
    }
}
