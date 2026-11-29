package br.com.imbazzu.frontSpring.relatorio.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class RelatorioViewControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    @WithMockUser(roles = "GESTAO")
    void paginaInicialApresentaAcessosSemFiltrosOuGraficos() throws Exception {
        mvc.perform(get("/relatorios"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"sidebar-menu\"")))
                .andExpect(content().string(containsString("class=\"nav-link text-white active\"")))
                .andExpect(content().string(containsString("id=\"btnToggleSidebar\"")))
                .andExpect(content().string(containsString("/relatorios/investigacao/pessoas")))
                .andExpect(content().string(containsString("/relatorios/investigacao/motoristas")))
                .andExpect(content().string(containsString("/relatorios/listas")))
                .andExpect(content().string(containsString("/relatorios/cidades-destinos")))
                .andExpect(content().string(containsString("/relatorios/agendamentos")))
                .andExpect(content().string(containsString("/relatorios/painel")))
                .andExpect(content().string(containsString("/relatorios/pdf-passageiros")))
                .andExpect(content().string(not(containsString("id=\"filtroForm\""))))
                .andExpect(content().string(not(containsString("id=\"formPdfPassageiros\""))))
                .andExpect(content().string(not(containsString("/js/relatorios.js"))));
    }

    @Test
    @WithMockUser(roles = "GESTAO")
    void painelApresentaIndicadoresSemFormularioPdf() throws Exception {
        mvc.perform(get("/relatorios/painel"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"filtroForm\"")))
                .andExpect(content().string(not(containsString("id=\"formPdfPassageiros\""))))
                .andExpect(content().string(containsString("aria-current=\"page\" class=\"active\">Painel geral")))
                .andExpect(content().string(containsString("id=\"chartAgendamentosPeriodo\"")))
                .andExpect(content().string(containsString("id=\"tabelaPessoasFrequentes\"")))
                .andExpect(content().string(containsString("id=\"metricsVeiculos\"")))
                .andExpect(content().string(containsString("id=\"metricsOperacional\"")))
                .andExpect(content().string(containsString("/css/relatorios.css")))
                .andExpect(content().string(containsString("/js/relatorios.js")))
                .andExpect(content().string(containsString("id=\"chartVeiculosSituacao\"")))
                .andExpect(content().string(containsString("id=\"chartOperacionalDistribuicao\"")))
                .andExpect(content().string(not(containsString("fragmentos/cabecalho"))));
    }

    @Test
    @WithMockUser(roles = "GESTAO")
    void pdfTemPaginaPropriaComFiltros() throws Exception {
        mvc.perform(get("/relatorios/pdf-passageiros"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("aria-current=\"page\" class=\"active\">PDF de passageiros")))
                .andExpect(content().string(containsString("id=\"formPdfPassageiros\"")))
                .andExpect(content().string(containsString("/relatorios/passageiros/pdf")))
                .andExpect(content().string(containsString("/relatorios/passageiros/opcoes")))
                .andExpect(content().string(containsString("id=\"pdfListas\"")))
                .andExpect(content().string(containsString("id=\"pdfCidade\"")))
                .andExpect(content().string(containsString("id=\"pdfDestino\"")))
                .andExpect(content().string(containsString("id=\"pdfTipoVeiculo\"")))
                .andExpect(content().string(not(containsString("id=\"filtroForm\""))))
                .andExpect(content().string(not(containsString("id=\"chartAgendamentosPeriodo\""))));
    }

    @Test
    @WithMockUser(roles = "GESTAO")
    void subpaginasDeAnaliseRenderizamSuasTabelas() throws Exception {
        mvc.perform(get("/relatorios/listas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Marcações por lista")))
                .andExpect(content().string(containsString("aria-current=\"page\" class=\"active\">Listas")))
                .andExpect(content().string(containsString("id=\"tabelaAnaliseListas\"")));

        mvc.perform(get("/relatorios/cidades-destinos"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Detalhes por destino")))
                .andExpect(content().string(containsString("id=\"tabelaAnaliseDestinos\"")));

        mvc.perform(get("/relatorios/agendamentos"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Detalhes por data"))))
                .andExpect(content().string(not(containsString("Agendamentos em cada data do período"))))
                .andExpect(content().string(containsString("id=\"graficoAnaliseDias\"")))
                .andExpect(content().string(containsString("id=\"graficoAnaliseMeses\"")))
                .andExpect(content().string(containsString("id=\"tabelaAnaliseHorarios\"")));
    }
}
