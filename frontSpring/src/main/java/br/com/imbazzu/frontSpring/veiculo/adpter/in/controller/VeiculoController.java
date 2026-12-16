package br.com.imbazzu.frontSpring.veiculo.adpter.in.controller;

import br.com.imbazzu.frontSpring.controller.dto.ResultadoPaginado;
import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.MensagemErroApi;
import br.com.imbazzu.frontSpring.veiculo.core.dto.TipoVeiculoResponseDto;
import br.com.imbazzu.frontSpring.veiculo.core.excecoes.VeiculoNaoEncontradoException;
import br.com.imbazzu.frontSpring.veiculo.core.porta.in.VeiculoApplicationPorta;
import io.github.wimdeblauwe.htmx.spring.boot.mvc.HtmxResponse;
import io.github.wimdeblauwe.htmx.spring.boot.mvc.HtmxReswap;
import io.github.wimdeblauwe.htmx.spring.boot.mvc.HxRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.UUID;

@Controller
@RequestMapping("veiculo")
public class VeiculoController {

    private final VeiculoApplicationPorta application;
    private final MensagemErroApi mensagemErro;

    public VeiculoController(VeiculoApplicationPorta application, MensagemErroApi mensagemErro){
        this.application = application;
        this.mensagemErro = mensagemErro;
    }

    @GetMapping
    public String inicio(Model model) {
        model.addAttribute("pagina", "veiculos");
        return "veiculo/inicio";
    }

    @GetMapping("/listar")
    public String listarVeiculos(
            @RequestParam(required = false, defaultValue = "") String busca,
            @RequestParam(defaultValue = "0") int pagina,
            Model model) {

        ResultadoPaginado<TipoVeiculoResponseDto> paginaVeiculos = application.listar(busca, pagina);
        model.addAttribute("veiculos", paginaVeiculos.conteudo());
        model.addAttribute("paginaAtual", pagina);
        model.addAttribute("totalPaginas", paginaVeiculos.totalPaginas());
        model.addAttribute("busca", busca);

        return "veiculo/tabVeiculosAtivos :: tabVeiculosAtivos";
    }

    @PatchMapping("/{id}/arquivar")
    @HxRequest
    public String arquivarVeiculo(@PathVariable UUID id,
                                  @RequestParam(defaultValue = "") String busca,
                                  @RequestParam(defaultValue = "0") int paginaLista,
                                  Model model, HtmxResponse response) {
        try {
            application.arquivar(id);
        } catch (VeiculoNaoEncontradoException e) {
            model.addAttribute("erro", "Veículo não encontrado ou removido.");
            response.setRetarget("#msgError");
            response.setReswap(HtmxReswap.outerHtml());
            return "veiculo/detalhesVeiculo :: msgerror";
        } catch (RestClientResponseException e) {
            model.addAttribute("erro", mensagemErro.de(e));
            response.setRetarget("#msgError");
            response.setReswap(HtmxReswap.outerHtml());
            return "veiculo/detalhesVeiculo :: msgerror";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao",
                    "Não foi possível confirmar o arquivamento. Recarregue a página antes de tentar novamente.");
            return "veiculo/formVeiculo :: erroAtualizacao";
        }
        try {
            var pagina = application.listar(busca, paginaLista);
            int ultimaPagina = Math.max(0, pagina.totalPaginas() - 1);
            if (paginaLista > ultimaPagina) {
                pagina = application.listar(busca, ultimaPagina);
            }
            model.addAttribute("veiculos", pagina.conteudo());
            model.addAttribute("paginaAtual", pagina.paginaAtual());
            model.addAttribute("totalPaginas", pagina.totalPaginas());
            model.addAttribute("busca", busca);
            return "veiculo/tabVeiculosAtivos :: atualizacaoLista";
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao",
                    "Tipo de veículo arquivado, mas não foi possível atualizar a lista. Recarregue a página.");
            return "veiculo/formVeiculo :: erroAtualizacao";
        }
    }

    @GetMapping("/limpar-modal")
    @HxRequest
    public String limparModal() {
        return "layout/vazio::vazio";
    }




}
