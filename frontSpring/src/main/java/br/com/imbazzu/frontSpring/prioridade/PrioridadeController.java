package br.com.imbazzu.frontSpring.prioridade;

import java.util.UUID;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.MensagemErroApi;
import io.github.wimdeblauwe.htmx.spring.boot.mvc.HxRequest;

@Controller
@RequestMapping("/prioridades")
public class PrioridadeController {
    private final PrioridadeApi api;
    private final MensagemErroApi mensagemErro;

    public PrioridadeController(PrioridadeApi api, MensagemErroApi mensagemErro) {
        this.api = api;
        this.mensagemErro = mensagemErro;
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("pagina", "prioridades");
        model.addAttribute("prioridades", api.listar().stream()
                .filter(prioridade -> !prioridade.arquivada()).toList());
        return "paginas/prioridade/prioridades";
    }

    @HxRequest
    @GetMapping("/listarArquivadas")
    public String listarArquivadas(Model model) {
        model.addAttribute("prioridadesArquivadas", api.listar().stream()
                .filter(PrioridadeApi.Prioridade::arquivada).toList());
        return "paginas/prioridade/tabPrioridadesArquivadas :: tabPrioridadesArquivadas";
    }

    @HxRequest
    @GetMapping("/abrirFormulario")
    public String formularioNovo() {
        return "paginas/prioridade/formPrioridade :: formPrioridade";
    }

    @HxRequest
    @GetMapping("/{id}/detalhes")
    public String detalhes(@PathVariable UUID id, Model model) {
        model.addAttribute("prioridade", api.buscar(id));
        return "paginas/prioridade/detalhesPrioridade :: detalhesPrioridade";
    }

    @HxRequest
    @GetMapping("/limpar-modal")
    public String limparModal() {
        return "layout/vazio :: vazio";
    }

    @PostMapping
    public String criar(@RequestParam String nome,
                        @RequestParam int quantidadeAcompanhantes, RedirectAttributes redirect) {
        try {
            api.criar(new PrioridadeApi.Dados(nome, quantidadeAcompanhantes));
            redirect.addFlashAttribute("sucesso", "Prioridade cadastrada.");
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", mensagemErro.de(e));
        }
        return "redirect:/prioridades";
    }

    @HxRequest
    @PostMapping
    public String criarHtmx(@RequestParam String nome, @RequestParam int quantidadeAcompanhantes, Model model) {
        try {
            api.criar(new PrioridadeApi.Dados(nome, quantidadeAcompanhantes));
        } catch (RestClientResponseException e) {
            model.addAttribute("erro", mensagemErro.de(e));
            model.addAttribute("nome", nome);
            model.addAttribute("quantidadeAcompanhantes", quantidadeAcompanhantes);
            return "paginas/prioridade/formPrioridade :: formPrioridade";
        }
        return atualizarListaAposSalvar(model, "Prioridade cadastrada.");
    }

    @PostMapping("/{id}")
    public String editar(@PathVariable UUID id, @RequestParam String nome,
                         @RequestParam int quantidadeAcompanhantes, RedirectAttributes redirect) {
        try {
            api.editar(id, new PrioridadeApi.Dados(nome, quantidadeAcompanhantes));
            redirect.addFlashAttribute("sucesso", "Prioridade atualizada.");
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", mensagemErro.de(e));
        }
        return "redirect:/prioridades";
    }

    @HxRequest
    @PostMapping("/{id}")
    public String editarHtmx(@PathVariable UUID id, @RequestParam String nome,
                             @RequestParam int quantidadeAcompanhantes, Model model) {
        try {
            api.editar(id, new PrioridadeApi.Dados(nome, quantidadeAcompanhantes));
        } catch (RestClientResponseException e) {
            model.addAttribute("prioridade", api.buscar(id));
            model.addAttribute("erroEdicao", mensagemErro.de(e));
            model.addAttribute("nomeEdicao", nome);
            model.addAttribute("acompanhantesEdicao", quantidadeAcompanhantes);
            return "paginas/prioridade/detalhesPrioridade :: detalhesPrioridade";
        }
        return atualizarListaAposSalvar(model, "Prioridade atualizada.");
    }

    private String atualizarListaAposSalvar(Model model, String mensagem) {
        return atualizarLista(model, mensagem,
                "Prioridade salva, mas não foi possível atualizar a lista. Recarregue a página.");
    }

    private String atualizarLista(Model model, String mensagem, String erroAtualizacao) {
        try {
            listar(model);
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao", erroAtualizacao);
            return "paginas/prioridade/formPrioridade :: erroAtualizacao";
        }
        model.addAttribute("sucesso", mensagem);
        model.addAttribute("atualizacaoOob", true);
        return "paginas/prioridade/formPrioridade :: cadastroSucesso";
    }

    @PostMapping("/{id}/arquivar")
    public String arquivar(@PathVariable UUID id, RedirectAttributes redirect) {
        return alterarStatus(id, true, redirect);
    }

    @HxRequest
    @PostMapping("/{id}/arquivar")
    public String arquivarHtmx(@PathVariable UUID id, Model model) {
        try {
            api.alterarStatus(id, true);
        } catch (RestClientResponseException e) {
            model.addAttribute("prioridade", api.buscar(id));
            model.addAttribute("erroAcao", mensagemErro.de(e));
            return "paginas/prioridade/detalhesPrioridade :: detalhesPrioridade";
        }
        return atualizarLista(model, "Prioridade arquivada.",
                "Prioridade arquivada, mas não foi possível atualizar a lista. Recarregue a página.");
    }

    @PostMapping("/{id}/desarquivar")
    public String desarquivar(@PathVariable UUID id, RedirectAttributes redirect) {
        return alterarStatus(id, false, redirect);
    }

    @HxRequest
    @PostMapping("/{id}/desarquivar")
    public String desarquivarHtmx(@PathVariable UUID id,
                                  @RequestParam(defaultValue = "false") boolean origemArquivadas,
                                  Model model) {
        try {
            api.alterarStatus(id, false);
        } catch (RestClientResponseException e) {
            model.addAttribute("erroAcao", mensagemErro.de(e));
            if (origemArquivadas) {
                return listarArquivadas(model);
            }
            model.addAttribute("prioridade", api.buscar(id));
            return "paginas/prioridade/detalhesPrioridade :: detalhesPrioridade";
        }
        if (!origemArquivadas) {
            return atualizarLista(model, "Prioridade reativada.",
                    "Prioridade reativada, mas não foi possível atualizar a lista. Recarregue a página.");
        }
        try {
            var todas = api.listar();
            model.addAttribute("prioridades", todas.stream().filter(prioridade -> !prioridade.arquivada()).toList());
            model.addAttribute("prioridadesArquivadas", todas.stream().filter(PrioridadeApi.Prioridade::arquivada).toList());
        } catch (RestClientException e) {
            model.addAttribute("erroAtualizacao",
                    "Prioridade reativada, mas não foi possível atualizar as listas. Recarregue a página.");
            return "paginas/prioridade/formPrioridade :: erroAtualizacao";
        }
        model.addAttribute("sucesso", "Prioridade reativada.");
        model.addAttribute("atualizacaoOob", true);
        return "paginas/prioridade/tabPrioridadesArquivadas :: reativacaoSucesso";
    }

    private String alterarStatus(UUID id, boolean arquivar, RedirectAttributes redirect) {
        try {
            api.alterarStatus(id, arquivar);
            redirect.addFlashAttribute("sucesso", arquivar ? "Prioridade arquivada." : "Prioridade reativada.");
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", mensagemErro.de(e));
        }
        return "redirect:/prioridades";
    }

    @PostMapping("/{id}/excluir")
    public String excluir(@PathVariable UUID id, RedirectAttributes redirect) {
        try {
            api.excluir(id);
            redirect.addFlashAttribute("sucesso", "Prioridade excluída.");
        } catch (RestClientResponseException e) {
            redirect.addFlashAttribute("erro", mensagemErro.de(e));
        }
        return "redirect:/prioridades";
    }
}
