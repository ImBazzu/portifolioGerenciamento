package br.com.imbazzu.frontSpring.relatorio.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import br.com.imbazzu.frontSpring.autenticacao.core.porta.out.RetryComRefreshPorta;
import java.util.List;
import java.util.UUID;
import java.time.LocalDate;
import java.time.LocalTime;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class RelatorioViewControllerTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private RetryComRefreshPorta retry;

    @Test
    @WithMockUser(roles = "GESTAO")
    void paginaInicialApresentaAcessosSemFiltrosOuGraficos() throws Exception {
        mvc.perform(get("/relatorios"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"sidebar-menu\"")))
                .andExpect(content().string(containsString("id=\"nav-group-gestao\" open=\"open\"")))
                .andExpect(content().string(containsString("href=\"/\" class=\"nav-link text-white\" title=\"Agendamentos\"")))
                .andExpect(content().string(not(containsString("id=\"nav-group-agendamentos\""))))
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
                .andExpect(content().string(not(containsString("id=\"chartAgendamentosPeriodo\""))));
    }

    @Test
    @WithMockUser(roles = "GESTAO")
    void painelApresentaIndicadoresSemFormularioPdf() throws Exception {
        mvc.perform(get("/relatorios/painel"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"filtroForm\"")))
                .andExpect(content().string(not(containsString("id=\"formPdfPassageiros\""))))
                .andExpect(content().string(containsString("id=\"nav-subgroup-relatorios\" open=\"open\"")))
                .andExpect(content().string(containsString("href=\"/relatorios/painel\" class=\"nav-link text-white active\"")))
                .andExpect(content().string(containsString("aria-current=\"page\"")))
                .andExpect(content().string(not(containsString("relatorio-subnavegacao"))))
                .andExpect(content().string(containsString("id=\"chartAgendamentosPeriodo\"")))
                .andExpect(content().string(containsString("id=\"tabelaPessoasFrequentes\"")))
                .andExpect(content().string(containsString("id=\"metricsVeiculos\"")))
                .andExpect(content().string(containsString("id=\"metricsOperacional\"")))
                .andExpect(content().string(containsString("hx-get=\"/relatorios/painel/agendamentos\"")))
                .andExpect(content().string(containsString("hx-get=\"/relatorios/painel/operacional\"")))
                .andExpect(content().string(containsString("hx-sync=\"this:replace\"")))
                .andExpect(content().string(containsString("/css/relatorios.css")))
                .andExpect(content().string(containsString("/js/relatorios.js")))
                .andExpect(content().string(containsString("id=\"chartVeiculosSituacao\"")))
                .andExpect(content().string(containsString("id=\"chartOperacionalDistribuicao\"")))
                .andExpect(content().string(not(containsString("fragmentos/cabecalho"))));
    }

    @Test
    void painelRenderizaFragmentosIndependentesEProtegeTexto() throws Exception {
        when(retry.executar(any())).thenReturn(new RelatorioPainelController.Agendamentos(3L, 1L,
                List.of(new RelatorioPainelController.PorData(LocalDate.of(2030, 1, 2), 3L, 1L)),
                List.of(new RelatorioPainelController.PorDestino("Hospital \"<teste>\"", 2L))));
        mvc.perform(get("/relatorios/painel/agendamentos").param("dataInicio", "2030-01-01"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().string(containsString("data-categoria=\"02/01/2030\"")))
                .andExpect(content().string(containsString("data-valor=\"2\"")))
                .andExpect(content().string(containsString("Hospital &quot;&lt;teste&gt;&quot;")))
                .andExpect(content().string(containsString("hx-swap-oob=\"innerHTML\"")));

        when(retry.executar(any())).thenReturn(new RelatorioPainelController.Pessoas(1L, 1L, 0L,
                List.of(new RelatorioPainelController.Frequente("<nome>", "Saúde", 2L)), List.of()));
        mvc.perform(get("/relatorios/painel/pessoas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("&lt;nome&gt;")))
                .andExpect(content().string(not(containsString("<nome>"))));

        when(retry.executar(any())).thenReturn(new RelatorioPainelController.Veiculos(3L, 2L, 1L));
        mvc.perform(get("/relatorios/painel/veiculos").param("dataFim", "2030-01-31"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-categoria=\"Ativos\" data-valor=\"2\"")));

        when(retry.executar(any())).thenReturn(new RelatorioPainelController.Operacional(2L, 1L, 0L));
        mvc.perform(get("/relatorios/painel/operacional"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-categoria=\"Cancelados\" data-valor=\"0\"")));

        when(retry.executar(any())).thenReturn(new RelatorioPainelController.Agendamentos(0L, 0L, List.of(), List.of()));
        mvc.perform(get("/relatorios/painel/agendamentos"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sem dados para o período selecionado.")));
        mvc.perform(get("/relatorios/painel/agendamentos").param("dataInicio", "2030-02-01").param("dataFim", "2030-01-01"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/relatorios/painel/inexistente")).andExpect(status().isNotFound());
    }

    @Test
    void painelLimitaDestinosEExplicitaFalhaDeConsulta() throws Exception {
        var destinos = java.util.stream.IntStream.range(0, 11)
                .mapToObj(i -> new RelatorioPainelController.PorDestino("Destino " + i, 1L)).toList();
        when(retry.executar(any())).thenReturn(new RelatorioPainelController.Agendamentos(0L, 0L, List.of(), destinos));
        mvc.perform(get("/relatorios/painel/agendamentos"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Destino 9")))
                .andExpect(content().string(not(containsString("Destino 10"))));

        when(retry.executar(any())).thenReturn(null);
        mvc.perform(get("/relatorios/painel/veiculos")).andExpect(status().isBadGateway());
        when(retry.executar(any())).thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY));
        mvc.perform(get("/relatorios/painel/pessoas")).andExpect(status().isBadGateway());
    }

    @Test
    @WithMockUser(roles = "GESTAO")
    void pdfTemPaginaPropriaComFiltros() throws Exception {
        mvc.perform(get("/relatorios/pdf-passageiros"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/relatorios/pdf-passageiros\" class=\"nav-link text-white active\"")))
                .andExpect(content().string(containsString("id=\"formPdfPassageiros\"")))
                .andExpect(content().string(containsString("/relatorios/passageiros/pdf")))
                .andExpect(content().string(containsString("/relatorios/passageiros/opcoes")))
                .andExpect(content().string(containsString("hx-get=\"/relatorios/passageiros/opcoes/formulario\"")))
                .andExpect(content().string(containsString("hx-trigger=\"load, click from:#carregarFiltrosPdf\"")))
                .andExpect(content().string(containsString("id=\"pdfListas\"")))
                .andExpect(content().string(containsString("id=\"pdfCidade\"")))
                .andExpect(content().string(containsString("id=\"pdfDestino\"")))
                .andExpect(content().string(containsString("id=\"pdfTipoVeiculo\"")))
                .andExpect(content().string(not(containsString("id=\"filtroForm\""))))
                .andExpect(content().string(not(containsString("id=\"chartAgendamentosPeriodo\""))));
    }

    @Test
    @WithMockUser(roles = "GESTAO")
    void filtrosPdfRenderizamSelecoesEFiltramDestinosPorCidade() throws Exception {
        var cidade = UUID.randomUUID();
        var outraCidade = UUID.randomUUID();
        var destino = UUID.randomUUID();
        var lista = UUID.randomUUID();
        var tipo = UUID.randomUUID();
        var opcoes = new PassageirosPeriodoController.Opcoes(
                List.of(new PassageirosPeriodoController.Opcao(lista, "Lista Saúde")),
                List.of(new PassageirosPeriodoController.Opcao(cidade, "Cidade A"),
                        new PassageirosPeriodoController.Opcao(outraCidade, "Cidade B")),
                List.of(new PassageirosPeriodoController.Destino(destino, "Hospital A", cidade),
                        new PassageirosPeriodoController.Destino(UUID.randomUUID(), "Hospital B", outraCidade)),
                List.of(new PassageirosPeriodoController.Opcao(tipo, "Carro")));
        when(retry.executar(any())).thenReturn(opcoes);
        mvc.perform(get("/relatorios/passageiros/opcoes/formulario")
                        .param("listas", lista.toString()).param("cidade", cidade.toString())
                        .param("destino", destino.toString()).param("tipoVeiculo", tipo.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Hospital A")))
                .andExpect(content().string(not(containsString("Hospital B"))))
                .andExpect(content().string(org.hamcrest.Matchers.matchesPattern(
                        "(?s).*value=\"" + lista + "\"\\s+selected=\"selected\".*")))
                .andExpect(content().string(org.hamcrest.Matchers.matchesPattern(
                        "(?s).*value=\"" + destino + "\" selected=\"selected\".*")))
                .andExpect(content().string(not(containsString("hx-trigger=\"load,"))));
    }

    @Test
    @WithMockUser(roles = "GESTAO")
    void subpaginasDeAnaliseRenderizamSuasTabelas() throws Exception {
        mvc.perform(get("/relatorios/listas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Marcações por lista")))
                .andExpect(content().string(containsString("href=\"/relatorios/listas\" class=\"nav-link text-white active\"")))
                .andExpect(content().string(containsString("id=\"tabelaAnaliseListas\"")))
                .andExpect(content().string(containsString("hx-get=\"/relatorios/analise/listas/dados\"")))
                .andExpect(content().string(containsString("hx-trigger=\"carregar-analise, submit\"")))
                .andExpect(content().string(containsString("name=\"dataInicio\"")))
                .andExpect(content().string(containsString("name=\"dataFim\"")));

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

    @Test
    @WithMockUser(roles = "GESTAO")
    void fragmentosDeAnaliseRenderizamDadosAgrupadosEProtegemTexto() throws Exception {
        var inicio = LocalDate.of(2030, 1, 1);
        var lista = UUID.randomUUID();
        var cidade = UUID.randomUUID();
        var destino = UUID.randomUUID();
        var registro = new PassageiroPeriodo(UUID.randomUUID(), "Pessoa", null, null, null, inicio,
                lista, "Saúde \"<teste>\"", cidade, "Cidade", destino, "Hospital", null, null,
                null, 0, 0, 0, null, LocalTime.of(7, 30), false, false, null);
        var cancelado = new PassageiroPeriodo(UUID.randomUUID(), "Pessoa", null, null, null, inicio,
                lista, "Saúde \"<teste>\"", cidade, "Cidade", destino, "Hospital", null, null,
                null, 0, 0, 0, null, LocalTime.of(7, 30), false, true, null);
        when(retry.executar(any())).thenReturn(List.of(registro, cancelado));

        mvc.perform(get("/relatorios/analise/listas/dados").param("dataInicio", "2030-01-01")
                        .param("dataFim", "2030-01-02").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().string(containsString("data-total=\"2\"")))
                .andExpect(content().string(containsString("data-ativos=\"1\"")))
                .andExpect(content().string(containsString("data-cancelados=\"1\"")))
                .andExpect(content().string(containsString("Saúde &quot;&lt;teste&gt;&quot;")))
                .andExpect(content().string(not(containsString("<teste>"))));
        mvc.perform(get("/relatorios/analise/cidades-destinos/dados").param("dataInicio", "2030-01-01")
                        .param("dataFim", "2030-01-02"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(">Hospital</td>")))
                .andExpect(content().string(containsString("data-cancelados=\"1\"")));
        mvc.perform(get("/relatorios/analise/agendamentos/dados").param("dataInicio", "2030-01-01")
                        .param("dataFim", "2030-01-02"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-inicio=\"2030-01-01\"")))
                .andExpect(content().string(containsString("data-fim=\"2030-01-02\"")))
                .andExpect(content().string(containsString("data-data=\"2030-01-01\"")))
                .andExpect(content().string(containsString(">07:30</td>")))
                .andExpect(content().string(containsString(">01/2030</td>")));
        mvc.perform(get("/relatorios/analise/listas/dados").param("dataInicio", "2030-02-01")
                        .param("dataFim", "2030-01-01"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/relatorios/analise/inexistente/dados").param("dataInicio", "2030-01-01")
                        .param("dataFim", "2030-01-02"))
                .andExpect(status().isNotFound());
    }
}
