package br.com.imbazzu.frontSpring.localidade.adpter.in.controller;

import br.com.imbazzu.frontSpring.controller.dto.ResultadoPaginado;
import br.com.imbazzu.frontSpring.localidade.core.dto.CidadeArquivadoResponseDto;
import br.com.imbazzu.frontSpring.localidade.core.dto.CidadeResponseDto;
import br.com.imbazzu.frontSpring.localidade.core.porta.in.LocalidadeApplicationPorta;
import br.com.imbazzu.frontSpring.localidade.core.excecoes.LocalidadeNaoEncontradaException;
import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.MensagemErroApi;
import io.github.wimdeblauwe.htmx.spring.boot.mvc.HxRequest;
import io.github.wimdeblauwe.htmx.spring.boot.mvc.HxTriggerAfterSettle;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.UUID;

@Controller
@RequestMapping("/localidade")
public class LocalidadeController {

    private final LocalidadeApplicationPorta application;
    private final MensagemErroApi mensagemErro;

    public LocalidadeController(LocalidadeApplicationPorta application, MensagemErroApi mensagemErro) {
        this.application = application;
        this.mensagemErro = mensagemErro;
    }

    @GetMapping
    public String inicio(Model model) {
        model.addAttribute("pagina", "localidade");
        return "localidade/inicio";
    }

    @HxRequest
    @GetMapping("/listar")
    public String listar(
            @RequestParam(defaultValue = "") String busca,
            @RequestParam(defaultValue = "0") int pagina,
            Model model) {
        ResultadoPaginado<CidadeResponseDto> resultado = application.listarCidades(busca, pagina);
        int ultimaPagina = Math.max(0, resultado.totalPaginas() - 1);
        if (pagina > ultimaPagina) {
            resultado = application.listarCidades(busca, ultimaPagina);
        }
        model.addAttribute("cidades", resultado.conteudo());
        model.addAttribute("paginaAtual", resultado.paginaAtual());
        model.addAttribute("totalPaginas", resultado.totalPaginas());
        model.addAttribute("busca", busca);
        return "localidade/tabCidadesAtivas :: tabCidadesAtivas";
    }

    @HxRequest
    @GetMapping("/listarArquivado")
    public String listarArquivadas(
            @RequestParam(defaultValue = "") String busca,
            @RequestParam(required = false) String buscaArquivadas,
            @RequestParam(defaultValue = "0") int pagina,
            Model model) {
        return carregarArquivadas(buscaArquivadas != null ? buscaArquivadas : busca, pagina, model);
    }

    private String carregarArquivadas(String busca, int pagina, Model model) {
        ResultadoPaginado<CidadeArquivadoResponseDto> resultado =
                application.listarCidadesArquivadas(busca, pagina);
        int ultimaPagina = Math.max(0, resultado.totalPaginas() - 1);
        if (pagina > ultimaPagina) {
            resultado = application.listarCidadesArquivadas(busca, ultimaPagina);
        }
        model.addAttribute("cidadesArquivadas", resultado.conteudo());
        model.addAttribute("paginaAtualArquivadas", resultado.paginaAtual());
        model.addAttribute("totalPaginasArquivadas", resultado.totalPaginas());
        model.addAttribute("buscaArquivadas", busca);
        return "localidade/tabCidadesArquivadas :: tabCidadesArquivadas";
    }

    @HxRequest
    @PatchMapping("/{id}/arquivar")
    public String arquivar(@PathVariable UUID id, @RequestParam(defaultValue = "") String busca,
                           @RequestParam(defaultValue = "0") int paginaLista, Model model) {
        try {
            application.arquivarCidade(id);
        } catch (RestClientResponseException e) {
            model.addAttribute("erroAtualizacao", mensagemErro.de(e));
            return "localidade/formCidade :: erroAtualizacao";
        } catch (LocalidadeNaoEncontradaException e) {
            model.addAttribute("erroAtualizacao", "Cidade não encontrada. Recarregue a página.");
            return "localidade/formCidade :: erroAtualizacao";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", "Não foi possível confirmar o arquivamento. Recarregue a página antes de tentar novamente.");
            return "localidade/formCidade :: erroAtualizacao";
        }
        try {
            listar(busca, paginaLista, model);
            return "localidade/tabCidadesAtivas :: atualizacaoLista";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", "Cidade arquivada, mas não foi possível atualizar a lista. Recarregue a página.");
            return "localidade/formCidade :: erroAtualizacao";
        }
    }

    @HxRequest
    @PatchMapping("/{id}/desarquivar")
    public String desarquivar(@PathVariable UUID id, @RequestParam(defaultValue = "") String busca,
                              @RequestParam(defaultValue = "0") int paginaLista,
                              @RequestParam(defaultValue = "") String buscaArquivadas,
                              @RequestParam(defaultValue = "0") int paginaArquivadas, Model model) {
        try {
            application.desarquivarCidade(id);
        } catch (RestClientResponseException e) {
            try {
                carregarArquivadas(buscaArquivadas, paginaArquivadas, model);
                model.addAttribute("erroGlobal", mensagemErro.de(e));
                return "localidade/tabCidadesArquivadas :: tabCidadesArquivadas";
            } catch (RestClientException consulta) {
                model.addAttribute("erroAtualizacao", mensagemErro.de(e) + " Não foi possível atualizar a lista. Recarregue a página.");
                return "localidade/formCidade :: erroAtualizacao";
            }
        } catch (LocalidadeNaoEncontradaException e) {
            model.addAttribute("erroAtualizacao", "Cidade não encontrada. Recarregue a página.");
            return "localidade/formCidade :: erroAtualizacao";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", "Não foi possível confirmar a restauração. Recarregue a página antes de tentar novamente.");
            return "localidade/formCidade :: erroAtualizacao";
        }
        try {
            carregarArquivadas(buscaArquivadas, paginaArquivadas, model);
            listar(busca, paginaLista, model);
            return "localidade/tabCidadesArquivadas :: restauracaoSucesso";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", "Cidade restaurada, mas não foi possível atualizar as listas. Recarregue a página.");
            return "localidade/formCidade :: erroAtualizacao";
        }
    }

    @HxRequest
    @DeleteMapping("/{id}")
    @HxTriggerAfterSettle({"listar-ativos", "listar-arquivados"})
    @ResponseBody
    public void deletar(@PathVariable UUID id) {
        application.deletarCidade(id);
    }

    @HxRequest
    @GetMapping("/limpar-modal")
    public String limparModal() {
        return "layout/vazio :: vazio";
    }
}
