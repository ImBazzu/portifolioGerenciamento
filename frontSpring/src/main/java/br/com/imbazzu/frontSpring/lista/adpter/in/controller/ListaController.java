package br.com.imbazzu.frontSpring.lista.adpter.in.controller;

import br.com.imbazzu.frontSpring.controller.dto.ResultadoPaginado;
import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.MensagemErroApi;
import br.com.imbazzu.frontSpring.lista.core.dto.ListaResponseDto;
import br.com.imbazzu.frontSpring.lista.core.porta.in.ListaApplicationPorta;
import io.github.wimdeblauwe.htmx.spring.boot.mvc.HxRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.UUID;

@Controller
@RequestMapping("/listas")
public class ListaController {

    private final ListaApplicationPorta application;
    private final ObjectMapper objectMapper;

    public ListaController(ListaApplicationPorta application, ObjectMapper objectMapper) {
        this.application = application;
        this.objectMapper = objectMapper;
    }

    @GetMapping
    public String inicio(Model model) {
        model.addAttribute("pagina", "listas");
        return "lista/inicio";
    }

    @HxRequest
    @GetMapping("/listar")
    public String listar(
            @RequestParam(required = false, defaultValue = "") String busca,
            @RequestParam(defaultValue = "0") int pagina,
            Model model) {
        ResultadoPaginado<ListaResponseDto> resultado = application.listarAtivas(busca, pagina);
        model.addAttribute("listas", resultado.conteudo());
        model.addAttribute("paginaAtual", resultado.paginaAtual());
        model.addAttribute("totalPaginas", resultado.totalPaginas());
        model.addAttribute("busca", busca);
        return "lista/tabListasAtivas :: tabListasAtivas";
    }

    @HxRequest
    @GetMapping("/listarArquivadas")
    public String listarArquivadas(
            @RequestParam(required = false, defaultValue = "") String busca,
            @RequestParam(required = false) String buscaArquivadas,
            @RequestParam(defaultValue = "0") int pagina,
            Model model) {
        return carregarArquivadas(buscaArquivadas != null ? buscaArquivadas : busca, pagina, model);
    }

    private String carregarArquivadas(String busca, int pagina, Model model) {
        ResultadoPaginado<ListaResponseDto> resultado = application.listarArquivadas(busca, pagina);
        int ultimaPagina = Math.max(0, resultado.totalPaginas() - 1);
        if (pagina > ultimaPagina) {
            resultado = application.listarArquivadas(busca, ultimaPagina);
        }
        model.addAttribute("listasArquivadas", resultado.conteudo());
        model.addAttribute("paginaAtualArquivadas", resultado.paginaAtual());
        model.addAttribute("totalPaginasArquivadas", resultado.totalPaginas());
        model.addAttribute("buscaArquivadas", busca);
        return "lista/tabListasArquivadas :: tabListasArquivadas";
    }

    @HxRequest
    @GetMapping("/{id}/detalhes")
    public String detalhes(@PathVariable UUID id, Model model) {
        model.addAttribute("lista", application.buscarAtiva(id));
        return "lista/detalhesLista :: detalhesLista";
    }

    @HxRequest
    @GetMapping("/{id}/detalhes-arquivada")
    public String detalhesArquivada(@PathVariable UUID id,
            @RequestParam(defaultValue = "") String busca,
            @RequestParam(defaultValue = "0") int pagina, Model model) {
        model.addAttribute("lista", application.buscarArquivada(id));
        model.addAttribute("buscaArquivadas", busca);
        model.addAttribute("paginaArquivadas", pagina);
        return "lista/detalhesLista :: detalhesLista";
    }

    @HxRequest
    @DeleteMapping("/{id}")
    public String deletar(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "") String busca,
            @RequestParam(defaultValue = "0") int pagina,
            Model model) {
        try {
            application.deletar(id);
        } catch (RestClientResponseException e) {
            try {
                model.addAttribute("erroGlobal", new MensagemErroApi(objectMapper).de(e));
                model.addAttribute("lista", application.buscarArquivada(id));
                model.addAttribute("buscaArquivadas", busca);
                model.addAttribute("paginaArquivadas", pagina);
                return "lista/detalhesLista :: detalhesLista";
            } catch (RestClientException | IllegalArgumentException consulta) {
                model.addAttribute("erroAtualizacao", new MensagemErroApi(objectMapper).de(e)
                        + " Não foi possível atualizar os detalhes. Recarregue a página.");
                return "lista/formLista :: erroAtualizacao";
            }
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", "Não foi possível confirmar a exclusão. Recarregue a página antes de tentar novamente.");
            return "lista/formLista :: erroAtualizacao";
        }
        try {
            return carregarArquivadas(busca, pagina, model);
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", "Lista excluída, mas não foi possível atualizar as listas arquivadas. Recarregue a página.");
            return "lista/formLista :: erroAtualizacao";
        }
    }

    @HxRequest
    @PatchMapping("/{id}/arquivar")
    public String arquivar(@PathVariable UUID id,
                           @RequestParam(defaultValue = "") String busca,
                           @RequestParam(defaultValue = "0") int paginaLista,
                           Model model) {
        try {
            application.arquivar(id);
        } catch (RestClientResponseException e) {
            model.addAttribute("erroGlobal", new MensagemErroApi(objectMapper).de(e));
            model.addAttribute("lista", application.buscarAtiva(id));
            return "lista/detalhesLista :: detalhesLista";
        }
        try {
            var resultado = application.listarAtivas(busca, paginaLista);
            int ultimaPagina = Math.max(0, resultado.totalPaginas() - 1);
            if (paginaLista > ultimaPagina) {
                resultado = application.listarAtivas(busca, ultimaPagina);
            }
            model.addAttribute("listas", resultado.conteudo());
            model.addAttribute("paginaAtual", resultado.paginaAtual());
            model.addAttribute("totalPaginas", resultado.totalPaginas());
            model.addAttribute("busca", busca);
            return "lista/tabListasAtivas :: atualizacaoLista";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao",
                    "Lista arquivada, mas não foi possível atualizar a tabela. Recarregue a página.");
            return "lista/formLista :: erroAtualizacao";
        }
    }

    @HxRequest
    @PatchMapping("/{id}/desarquivar")
    public String desarquivar(@PathVariable UUID id,
                              @RequestParam(defaultValue = "") String busca,
                              @RequestParam(defaultValue = "0") int paginaLista,
                              @RequestParam(defaultValue = "") String buscaArquivadas,
                              @RequestParam(defaultValue = "0") int paginaArquivadas,
                              Model model) {
        try {
            application.desarquivar(id);
        } catch (RestClientResponseException e) {
            String mensagem = new MensagemErroApi(objectMapper).de(e);
            try {
                carregarArquivadas(buscaArquivadas, paginaArquivadas, model);
                model.addAttribute("erroGlobal", mensagem);
                return "lista/tabListasArquivadas :: tabListasArquivadas";
            } catch (RestClientException consulta) {
                model.addAttribute("erroAtualizacao",
                        mensagem + " Não foi possível atualizar a lista. Recarregue a página.");
                return "lista/formLista :: erroAtualizacao";
            }
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao",
                    "Não foi possível confirmar a restauração. Recarregue a página antes de tentar novamente.");
            return "lista/formLista :: erroAtualizacao";
        }
        try {
            carregarArquivadas(buscaArquivadas, paginaArquivadas, model);
            listar(busca, paginaLista, model);
            return "lista/tabListasArquivadas :: restauracaoSucesso";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao",
                    "Lista restaurada, mas não foi possível atualizar as tabelas. Recarregue a página.");
            return "lista/formLista :: erroAtualizacao";
        }
    }

    @HxRequest
    @GetMapping("/limpar-modal")
    public String limparModal() {
        return "layout/vazio :: vazio";
    }
}
