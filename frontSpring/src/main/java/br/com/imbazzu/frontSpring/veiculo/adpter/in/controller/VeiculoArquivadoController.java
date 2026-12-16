package br.com.imbazzu.frontSpring.veiculo.adpter.in.controller;

import io.github.wimdeblauwe.htmx.spring.boot.mvc.HxRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.MensagemErroApi;
import br.com.imbazzu.frontSpring.veiculo.core.excecoes.VeiculoNaoEncontradoException;
import br.com.imbazzu.frontSpring.veiculo.core.porta.in.VeiculoApplicationPorta;

import java.util.UUID;

@Controller
@RequestMapping("/veiculo")
public class VeiculoArquivadoController {

    private final VeiculoApplicationPorta application;
    private final MensagemErroApi mensagemErro;

    public VeiculoArquivadoController(VeiculoApplicationPorta application, MensagemErroApi mensagemErro){
        this.application = application;
        this.mensagemErro = mensagemErro;
    }

    @GetMapping("/listarArquivado")
    @HxRequest
    public String listarVeiculosArquivados(
            @RequestParam(required = false, defaultValue = "") String busca,
            @RequestParam(required = false) String buscaArquivados,
            @RequestParam(defaultValue = "0") int pagina,
            Model model) {
        return carregarArquivados(buscaArquivados != null ? buscaArquivados : busca, pagina, model);
    }

    private String carregarArquivados(String busca, int pagina, Model model) {
        var paginaArquivados = application.listarArquivados(busca, pagina);
        int ultimaPagina = Math.max(0, paginaArquivados.totalPaginas() - 1);
        if (pagina > ultimaPagina) {
            paginaArquivados = application.listarArquivados(busca, ultimaPagina);
        }

        model.addAttribute("veiculosArquivados", paginaArquivados.conteudo());
        model.addAttribute("paginaAtualArquivados", paginaArquivados.paginaAtual());
        model.addAttribute("totalPaginasArquivados", paginaArquivados.totalPaginas());
        model.addAttribute("buscaArquivados", busca);

        return "veiculo/tabVeiculosArquivados :: tabVeiculosArquivados";
    }


    @PatchMapping("/{id}/desarquivar")
    @HxRequest
    public String desarquivarVeiculo(@PathVariable UUID id,
                                     @RequestParam(defaultValue = "") String busca,
                                     @RequestParam(defaultValue = "0") int paginaLista,
                                     @RequestParam(defaultValue = "") String buscaArquivados,
                                     @RequestParam(defaultValue = "0") int paginaArquivados,
                                     Model model) {
        try {
            application.desarquivar(id);
        } catch (RestClientResponseException e) {
            try {
                carregarArquivados(buscaArquivados, paginaArquivados, model);
                model.addAttribute("erroGlobal", mensagemErro.de(e));
                return "veiculo/tabVeiculosArquivados :: tabVeiculosArquivados";
            } catch (RestClientException consulta) {
                model.addAttribute("erroAtualizacao", mensagemErro.de(e) + " Não foi possível atualizar a lista. Recarregue a página.");
                return "veiculo/formVeiculo :: erroAtualizacao";
            }
        } catch (VeiculoNaoEncontradoException e) {
            model.addAttribute("erroAtualizacao", "Veículo não encontrado. Recarregue a página.");
            return "veiculo/formVeiculo :: erroAtualizacao";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", "Não foi possível confirmar a restauração. Recarregue a página antes de tentar novamente.");
            return "veiculo/formVeiculo :: erroAtualizacao";
        }
        try {
            carregarArquivados(buscaArquivados, paginaArquivados, model);
            var ativas = application.listar(busca, paginaLista);
            model.addAttribute("veiculos", ativas.conteudo());
            model.addAttribute("paginaAtual", ativas.paginaAtual());
            model.addAttribute("totalPaginas", ativas.totalPaginas());
            model.addAttribute("busca", busca);
            return "veiculo/tabVeiculosArquivados :: restauracaoSucesso";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", "Tipo de veículo restaurado, mas não foi possível atualizar as listas. Recarregue a página.");
            return "veiculo/formVeiculo :: erroAtualizacao";
        }
    }


}
