package br.com.imbazzu.frontSpring.especificacao.adpter.in.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;

import br.com.imbazzu.frontSpring.controller.dto.ResultadoPaginado;
import br.com.imbazzu.frontSpring.especificacao.core.dto.EspecificacaoRequestDto;
import br.com.imbazzu.frontSpring.especificacao.core.dto.EspecificacaoResponseDto;
import br.com.imbazzu.frontSpring.especificacao.core.excecoes.EspecificacaoDuplicadaException;
import br.com.imbazzu.frontSpring.especificacao.core.porta.in.EspecificacaoApplicationPorta;
import br.com.imbazzu.frontSpring.prioridade.PrioridadeApi;
import org.junit.jupiter.api.BeforeEach;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class EspecificacaoControllerTest {
    private static final UUID PRIORIDADE_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private EspecificacaoApplicationPorta application;

    @MockitoBean
    private PrioridadeApi prioridades;

    @BeforeEach
    void configurarPrioridades() {
        when(prioridades.listar()).thenReturn(List.of(new PrioridadeApi.Prioridade(PRIORIDADE_ID, "Alta", 2, false, 0)));
    }

    @Test
    void cadastrarPrioridadeHtmxAtualizaListaEAlertaPorOob() throws Exception {
        mvc.perform(post("/prioridades").header("HX-Request", "true")
                        .param("nome", "Especial").param("quantidadeAcompanhantes", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("innerHTML:#prioridades-alertas")))
                .andExpect(content().string(containsString("Prioridade cadastrada.")))
                .andExpect(content().string(containsString("id=\"prioridades-lista\"")))
                .andExpect(content().string(containsString("hx-swap-oob=\"outerHTML\"")))
                .andExpect(content().string(containsString("Alta")));
        verify(prioridades).criar(new PrioridadeApi.Dados("Especial", 2));
    }

    @Test
    void erroAoCadastrarPrioridadeHtmxMantemDadosNoModal() throws Exception {
        var dados = new PrioridadeApi.Dados("Especial", 2);
        doThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflito",
                org.springframework.http.HttpHeaders.EMPTY,
                "{\"message\":\"Nome duplicado\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                java.nio.charset.StandardCharsets.UTF_8)).when(prioridades).criar(dados);
        mvc.perform(post("/prioridades").header("HX-Request", "true")
                        .param("nome", "Especial").param("quantidadeAcompanhantes", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nome duplicado")))
                .andExpect(content().string(containsString("value=\"Especial\"")))
                .andExpect(content().string(containsString("value=\"2\"")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))));
    }

    @Test
    void editarPrioridadeHtmxAtualizaListaEAlertaPorOob() throws Exception {
        mvc.perform(post("/prioridades/{id}", PRIORIDADE_ID).header("HX-Request", "true")
                        .param("nome", "Especial").param("quantidadeAcompanhantes", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Prioridade atualizada.")))
                .andExpect(content().string(containsString("innerHTML:#prioridades-alertas")))
                .andExpect(content().string(containsString("hx-swap-oob=\"outerHTML\"")));
        verify(prioridades).editar(PRIORIDADE_ID, new PrioridadeApi.Dados("Especial", 2));
    }

    @Test
    void arquivarPrioridadeHtmxAtualizaListaEAlertaPorOob() throws Exception {
        mvc.perform(post("/prioridades/{id}/arquivar", PRIORIDADE_ID).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Prioridade arquivada.")))
                .andExpect(content().string(containsString("innerHTML:#prioridades-alertas")))
                .andExpect(content().string(containsString("hx-swap-oob=\"outerHTML\"")));
        verify(prioridades).alterarStatus(PRIORIDADE_ID, true);
    }

    @Test
    void erroAoArquivarPrioridadePermaneceNoModal() throws Exception {
        when(prioridades.buscar(PRIORIDADE_ID))
                .thenReturn(new PrioridadeApi.Prioridade(PRIORIDADE_ID, "Alta", 1, false, 0));
        doThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflito",
                org.springframework.http.HttpHeaders.EMPTY,
                "{\"message\":\"Não foi possível arquivar\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                java.nio.charset.StandardCharsets.UTF_8)).when(prioridades).alterarStatus(PRIORIDADE_ID, true);
        mvc.perform(post("/prioridades/{id}/arquivar", PRIORIDADE_ID).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Não foi possível arquivar")))
                .andExpect(content().string(containsString("Alta")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))));
    }

    @Test
    void falhaNaConsultaAposArquivarInformaOperacaoConcluida() throws Exception {
        when(prioridades.listar()).thenThrow(new ResourceAccessException("Indisponível"));
        mvc.perform(post("/prioridades/{id}/arquivar", PRIORIDADE_ID).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Prioridade arquivada, mas não foi possível atualizar a lista.")))
                .andExpect(content().string(not(containsString("type=\"submit\""))));
        verify(prioridades).alterarStatus(PRIORIDADE_ID, true);
    }

    @Test
    void desarquivarNaListaAtualizaModalEListaAtivaPorOob() throws Exception {
        var outra = new PrioridadeApi.Prioridade(UUID.randomUUID(), "Outra arquivada", 1, true, 0);
        when(prioridades.listar()).thenReturn(List.of(
                new PrioridadeApi.Prioridade(PRIORIDADE_ID, "Alta reativada", 2, false, 0), outra));

        mvc.perform(post("/prioridades/{id}/desarquivar", PRIORIDADE_ID).header("HX-Request", "true")
                        .param("origemArquivadas", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Prioridades arquivadas")))
                .andExpect(content().string(containsString("Outra arquivada")))
                .andExpect(content().string(containsString("Alta reativada")))
                .andExpect(content().string(containsString("Prioridade reativada.")))
                .andExpect(content().string(containsString("innerHTML:#prioridades-alertas")))
                .andExpect(content().string(containsString("hx-swap-oob=\"outerHTML\"")));
        verify(prioridades).alterarStatus(PRIORIDADE_ID, false);
    }

    @Test
    void formulariosDeReativacaoEnviamPedidoHtmxComOrigemCorreta() throws Exception {
        var arquivada = new PrioridadeApi.Prioridade(PRIORIDADE_ID, "Alta arquivada", 2, true, 0);
        when(prioridades.listar()).thenReturn(List.of(arquivada));
        when(prioridades.buscar(PRIORIDADE_ID)).thenReturn(arquivada);

        mvc.perform(get("/prioridades/listarArquivadas").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-post=\"/prioridades/" + PRIORIDADE_ID + "/desarquivar\"")))
                .andExpect(content().string(containsString("name=\"origemArquivadas\" value=\"true\"")));
        mvc.perform(get("/prioridades/{id}/detalhes", PRIORIDADE_ID).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-post=\"/prioridades/" + PRIORIDADE_ID + "/desarquivar\"")))
                .andExpect(content().string(not(containsString("name=\"origemArquivadas\""))));
    }

    @Test
    void desarquivarNosDetalhesFechaModalEAtualizaListaPorOob() throws Exception {
        mvc.perform(post("/prioridades/{id}/desarquivar", PRIORIDADE_ID).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Prioridade reativada.")))
                .andExpect(content().string(containsString("hx-swap-oob=\"outerHTML\"")))
                .andExpect(content().string(not(containsString("custom-modal-backdrop"))));
        verify(prioridades).alterarStatus(PRIORIDADE_ID, false);
    }

    @Test
    void erroAoDesarquivarNaListaMantemModalEExibeErro() throws Exception {
        when(prioridades.listar()).thenReturn(List.of(
                new PrioridadeApi.Prioridade(PRIORIDADE_ID, "Alta arquivada", 2, true, 0)));
        doThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflito",
                org.springframework.http.HttpHeaders.EMPTY,
                "{\"message\":\"Não foi possível reativar\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                java.nio.charset.StandardCharsets.UTF_8)).when(prioridades).alterarStatus(PRIORIDADE_ID, false);
        mvc.perform(post("/prioridades/{id}/desarquivar", PRIORIDADE_ID).header("HX-Request", "true")
                        .param("origemArquivadas", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Não foi possível reativar")))
                .andExpect(content().string(containsString("Alta arquivada")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))));
    }

    @Test
    void erroAoDesarquivarNosDetalhesMantemModalEExibeErro() throws Exception {
        when(prioridades.buscar(PRIORIDADE_ID))
                .thenReturn(new PrioridadeApi.Prioridade(PRIORIDADE_ID, "Alta arquivada", 2, true, 0));
        doThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflito",
                org.springframework.http.HttpHeaders.EMPTY,
                "{\"message\":\"Não foi possível reativar\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                java.nio.charset.StandardCharsets.UTF_8)).when(prioridades).alterarStatus(PRIORIDADE_ID, false);
        mvc.perform(post("/prioridades/{id}/desarquivar", PRIORIDADE_ID).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Não foi possível reativar")))
                .andExpect(content().string(containsString("Alta arquivada")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))));
    }

    @Test
    void falhaNaConsultaAposDesarquivarInformaOperacaoConcluida() throws Exception {
        when(prioridades.listar()).thenThrow(new ResourceAccessException("Indisponível"));
        mvc.perform(post("/prioridades/{id}/desarquivar", PRIORIDADE_ID).header("HX-Request", "true")
                        .param("origemArquivadas", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Prioridade reativada, mas não foi possível atualizar as listas.")))
                .andExpect(content().string(not(containsString("type=\"submit\""))));
        verify(prioridades).alterarStatus(PRIORIDADE_ID, false);
    }

    @Test
    void erroAoEditarPrioridadeMantemDadosEFormularioAberto() throws Exception {
        when(prioridades.buscar(PRIORIDADE_ID))
                .thenReturn(new PrioridadeApi.Prioridade(PRIORIDADE_ID, "Alta", 1, false, 0));
        doThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflito",
                org.springframework.http.HttpHeaders.EMPTY,
                "{\"message\":\"Nome duplicado\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                java.nio.charset.StandardCharsets.UTF_8))
                .when(prioridades).editar(PRIORIDADE_ID, new PrioridadeApi.Dados("Especial", 2));
        mvc.perform(post("/prioridades/{id}", PRIORIDADE_ID).header("HX-Request", "true")
                        .param("nome", "Especial").param("quantidadeAcompanhantes", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nome duplicado")))
                .andExpect(content().string(containsString("class=\"collapse show\"")))
                .andExpect(content().string(containsString("value=\"Especial\"")))
                .andExpect(content().string(containsString("value=\"2\"")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))));
    }

    @Test
    void informaQuandoPrioridadeFoiSalvaMasListaEstaIndisponivel() throws Exception {
        when(prioridades.listar()).thenThrow(new ResourceAccessException("Indisponível"));
        mvc.perform(post("/prioridades/{id}", PRIORIDADE_ID).header("HX-Request", "true")
                        .param("nome", "Especial").param("quantidadeAcompanhantes", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Prioridade salva, mas não foi possível atualizar a lista.")))
                .andExpect(content().string(not(containsString("type=\"submit\""))));
        verify(prioridades).editar(PRIORIDADE_ID, new PrioridadeApi.Dados("Especial", 2));
    }

    @Test
    void carregaTabelaComPrioridade() throws Exception {
        var especificacao = new EspecificacaoResponseDto(UUID.randomUUID(), "Padrão",
                PRIORIDADE_ID, "Moderada", null, null);
        when(application.listar("", false, 0))
                .thenReturn(new ResultadoPaginado<>(List.of(especificacao), 0, 10, 1, 1));

        mvc.perform(get("/especificacoes/listar").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Padrão")))
                .andExpect(content().string(containsString("Moderada")))
                .andExpect(content().string(containsString("id=\"inputBuscaEspecificacao\"")))
                .andExpect(content().string(containsString("hx-preserve=\"true\"")))
                .andExpect(content().string(containsString("badge text-bg-secondary")));
    }

    @Test
    void buscaAtivaAceitaFiltroDaTabela() throws Exception {
        when(application.listar("Trans", false, 0))
                .thenReturn(new ResultadoPaginado<>(List.of(), 0, 10, 0, 0));
        mvc.perform(get("/especificacoes/listar").header("HX-Request", "true").param("filtroNome", "Trans"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"filtroNome\" value=\"Trans\"")));
    }

    @Test
    @WithMockUser(roles = "GESTAO")
    void paginaIniciaCarregamentoDaTabela() throws Exception {
        mvc.perform(get("/especificacoes"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<h1>Especificações</h1>")))
                .andExpect(content().string(containsString("id=\"nav-group-cadastros\" open=\"open\"")))
                .andExpect(content().string(containsString("href=\"/especificacoes\" class=\"nav-link text-white active\"")))
                .andExpect(content().string(not(containsString("area-subnavegacao"))))
                .andExpect(content().string(containsString("href=\"/prioridades\"")))
                .andExpect(content().string(containsString("hx-get=\"/especificacoes/abrirFormulario\"")))
                .andExpect(content().string(matchesPattern(
                        "(?s).*hx-get=\"/especificacoes/listar\\?arquivadas=true\"\\s+hx-target=\"#modal\".*")))
                .andExpect(content().string(containsString("hx-get=\"/especificacoes/listar\"")));
    }

    @Test
    @WithMockUser(roles = "GESTAO")
    void paginaDePrioridadesUsaNavegacaoLateralDaAreaDeCadastros() throws Exception {
        mvc.perform(get("/prioridades"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"nav-group-cadastros\" open=\"open\"")))
                .andExpect(content().string(containsString("href=\"/prioridades\" class=\"nav-link text-white active\"")))
                .andExpect(content().string(not(containsString("area-subnavegacao"))))
                .andExpect(content().string(containsString("href=\"/especificacoes\"")));
    }

    @Test
    void carregaTabelaDeArquivadasComPrioridade() throws Exception {
        var especificacao = new EspecificacaoResponseDto(UUID.randomUUID(), "Arquivada",
                PRIORIDADE_ID, "Alta", null, LocalDate.of(2026, 1, 15));
        when(application.listar("Arq", true, 1))
                .thenReturn(new ResultadoPaginado<>(List.of(especificacao), 1, 10, 30, 3));

        mvc.perform(get("/especificacoes/listar").param("arquivadas", "true").param("nome", "Arq")
                        .param("pagina", "1").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("aria-labelledby=\"especificacoesArquivadasTitulo\"")))
                .andExpect(content().string(containsString("atualizar-especificacoes from:body")))
                .andExpect(content().string(containsString("nome=Arq&amp;arquivadas=true&amp;pagina=2")))
                .andExpect(content().string(containsString("hx-target=\"#modal\"")))
                .andExpect(content().string(containsString("/especificacoes/" + especificacao.id() + "/desarquivar")))
                .andExpect(content().string(containsString("Arquivada")))
                .andExpect(content().string(containsString("Alta")))
                .andExpect(content().string(containsString("badge text-bg-secondary")))
                .andExpect(content().string(containsString("15/01/2026")));
        when(application.listar("Arq", true, 1))
                .thenReturn(new ResultadoPaginado<>(List.of(), 1, 20, 40, 2));
        when(application.listar("Ativa", false, 2))
                .thenReturn(new ResultadoPaginado<>(List.of(), 2, 20, 60, 3));
        mvc.perform(patch("/especificacoes/{id}/desarquivar", especificacao.id()).header("HX-Request", "true")
                        .param("origemArquivadas", "true").param("nomeArquivadas", "Arq")
                        .param("paginaArquivadas", "1").param("filtroNome", "Ativa").param("paginaLista", "2"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"))
                .andExpect(content().string(containsString("id=\"especificacoes-lista\" hx-swap-oob=\"innerHTML\"")))
                .andExpect(content().string(containsString("name=\"paginaArquivadas\" value=\"1\"")))
                .andExpect(content().string(containsString("name=\"paginaLista\" value=\"2\"")))
                .andExpect(content().string(containsString("value=\"Arq\"")))
                .andExpect(content().string(containsString("value=\"Ativa\"")));
        verify(application).desarquivar(especificacao.id());
    }

    @Test
    void arquivarEspecificacaoAtualizaTabelaMantendoFiltro() throws Exception {
        var id = UUID.randomUUID();
        when(application.listar("Urg", false, 1))
                .thenReturn(new ResultadoPaginado<>(List.of(), 1, 20, 25, 2));
        mvc.perform(patch("/especificacoes/{id}/arquivar", id).header("HX-Request", "true")
                        .param("filtroNome", "Urg").param("paginaLista", "1"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"))
                .andExpect(content().string(containsString("id=\"especificacoes-lista\" hx-swap-oob=\"innerHTML\"")))
                .andExpect(content().string(containsString("name=\"paginaLista\" value=\"1\"")))
                .andExpect(content().string(containsString("value=\"Urg\"")));
        verify(application).arquivar(id);
    }

    @Test
    void erroAoRestaurarEspecificacaoMantemListaArquivada() throws Exception {
        var id = UUID.randomUUID();
        var arquivada = new EspecificacaoResponseDto(id, "Arquivada", PRIORIDADE_ID, "Alta", null, LocalDate.now());
        when(application.listar("Arq", true, 0)).thenReturn(new ResultadoPaginado<>(List.of(arquivada), 0, 20, 1, 1));
        doThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflito",
                org.springframework.http.HttpHeaders.EMPTY,
                "{\"message\":\"Não foi possível restaurar\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                java.nio.charset.StandardCharsets.UTF_8)).when(application).desarquivar(id);
        mvc.perform(patch("/especificacoes/{id}/desarquivar", id).header("HX-Request", "true")
                        .param("origemArquivadas", "true").param("nomeArquivadas", "Arq"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Não foi possível restaurar")))
                .andExpect(content().string(containsString("Arquivada")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))));
    }

    @Test
    void falhaAposRestaurarEspecificacaoInformaOperacaoConcluida() throws Exception {
        var id = UUID.randomUUID();
        when(application.listar("", true, 0)).thenThrow(new ResourceAccessException("Indisponível"));
        mvc.perform(patch("/especificacoes/{id}/desarquivar", id).header("HX-Request", "true")
                        .param("origemArquivadas", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Especificação restaurada, mas não foi possível atualizar as listas.")))
                .andExpect(content().string(not(containsString("type=\"submit\""))));
        verify(application).desarquivar(id);
    }

    @Test
    void carregaDetalhesComPrioridade() throws Exception {
        var id = UUID.randomUUID();
        when(application.buscar(id)).thenReturn(new EspecificacaoResponseDto(
                id, "Urgência", PRIORIDADE_ID, "Urgente", null, null));

        mvc.perform(get("/especificacoes/{id}/detalhes", id).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Urgência")))
                .andExpect(content().string(containsString("Urgente")))
                .andExpect(content().string(containsString("badge text-bg-secondary")))
                .andExpect(content().string(containsString("/especificacoes/" + id + "/arquivar")))
                .andExpect(content().string(not(containsString("hx-delete="))))
                .andExpect(content().string(not(containsString("/desarquivar"))));
    }

    @Test
    void detalhesArquivadosPermitemDesarquivarEExcluir() throws Exception {
        var id = UUID.randomUUID();
        when(application.buscarArquivado(id)).thenReturn(new EspecificacaoResponseDto(
                id, "Transporte", PRIORIDADE_ID, "Alta", "Observação", LocalDate.of(2026, 1, 15)));
        mvc.perform(get("/especificacoes/{id}/detalhes/arquivado", id).param("nome", "Transporte")
                        .param("pagina", "1").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Observação")))
                .andExpect(content().string(containsString("/especificacoes/" + id + "/desarquivar")))
                .andExpect(content().string(containsString("hx-delete=\"/especificacoes/" + id + "?nome=Transporte&amp;pagina=1\"")))
                .andExpect(content().string(containsString("/especificacoes/listar?arquivadas=true&amp;nome=Transporte&amp;pagina=1")))
                .andExpect(content().string(not(containsString("/" + id + "/arquivar"))));
        mvc.perform(delete("/especificacoes/{id}", id).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(header().string("HX-Trigger-After-Settle", "atualizar-especificacoes"));
        verify(application).excluir(id);
    }

    @Test
    void exibeErroAoExcluirEspecificacaoVinculada() throws Exception {
        var id = UUID.randomUUID();
        when(application.buscarArquivado(id)).thenReturn(new EspecificacaoResponseDto(
                id, "Transporte", PRIORIDADE_ID, "Alta", "", LocalDate.of(2026, 1, 15)));
        doThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflict", null,
                "{\"message\":\"Especificação vinculada\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                java.nio.charset.StandardCharsets.UTF_8)).when(application).excluir(id);
        mvc.perform(delete("/especificacoes/{id}", id).param("nome", "Transporte").param("pagina", "1")
                        .header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Especificação vinculada")))
                .andExpect(content().string(containsString("/especificacoes/listar?arquivadas=true&amp;nome=Transporte&amp;pagina=1")))
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"));
    }

    @Test
    void abreFormularioDeCadastroComPrioridades() throws Exception {
        mvc.perform(get("/especificacoes/abrirFormulario").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-post=\"/especificacoes\"")))
                .andExpect(content().string(containsString("hx-include=\"#especificacoes-lista\"")))
                .andExpect(content().string(containsString("value=\"" + PRIORIDADE_ID + "\"")))
                .andExpect(content().string(containsString("Alta")));
    }

    @Test
    void paginaPermiteCadastrarEEditarPrioridades() throws Exception {
        mvc.perform(get("/prioridades"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Alta")))
                .andExpect(content().string(containsString("hx-get=\"/prioridades/abrirFormulario\"")))
                .andExpect(content().string(not(containsString("name=\"quantidadeAcompanhantes\""))))
                .andExpect(content().string(containsString("/prioridades/" + PRIORIDADE_ID + "/detalhes")));

        mvc.perform(get("/prioridades/abrirFormulario").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Cadastrar Prioridade")))
                .andExpect(content().string(containsString("action=\"/prioridades\"")))
                .andExpect(content().string(containsString("name=\"quantidadeAcompanhantes\"")))
                .andExpect(content().string(not(containsString("name=\"buscarNaResidencia\""))))
                .andExpect(content().string(containsString("hx-get=\"/prioridades/limpar-modal\"")));

        mvc.perform(post("/prioridades").param("nome", "Especial")
                        .param("quantidadeAcompanhantes", "2"))
                .andExpect(status().is3xxRedirection());
        verify(prioridades).criar(new PrioridadeApi.Dados("Especial", 2));

        mvc.perform(post("/prioridades/{id}", PRIORIDADE_ID).param("nome", "Alta")
                        .param("quantidadeAcompanhantes", "1"))
                .andExpect(status().is3xxRedirection());
        verify(prioridades).editar(PRIORIDADE_ID, new PrioridadeApi.Dados("Alta", 1));
    }

    @Test
    void paginaPermiteArquivarReativarEExcluir() throws Exception {
        var arquivada = UUID.randomUUID();
        when(prioridades.listar()).thenReturn(List.of(
                new PrioridadeApi.Prioridade(PRIORIDADE_ID, "Ativa", 0, false, 0),
                new PrioridadeApi.Prioridade(arquivada, "Arquivada", 0, true, 0)));
        when(prioridades.buscar(PRIORIDADE_ID)).thenReturn(new PrioridadeApi.Prioridade(PRIORIDADE_ID, "Ativa", 2, false, 0));
        when(prioridades.buscar(arquivada)).thenReturn(new PrioridadeApi.Prioridade(arquivada, "Arquivada", 0, true, 0));
        mvc.perform(get("/prioridades"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/prioridades/" + PRIORIDADE_ID + "/detalhes")))
                .andExpect(content().string(not(containsString("/prioridades/" + arquivada + "/detalhes"))))
                .andExpect(content().string(not(containsString("/excluir"))));
        mvc.perform(get("/prioridades/{id}/detalhes", PRIORIDADE_ID).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/prioridades/" + PRIORIDADE_ID + "/arquivar")))
                .andExpect(content().string(containsString("Acompanhantes")))
                .andExpect(content().string(not(containsString("Busca na residência"))))
                .andExpect(content().string(not(containsString("/excluir"))))
                .andExpect(content().string(not(containsString("/desarquivar"))));
        mvc.perform(get("/prioridades/{id}/detalhes", arquivada).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/prioridades/" + arquivada + "/desarquivar")))
                .andExpect(content().string(not(containsString("/" + arquivada + "/arquivar"))))
                .andExpect(content().string(containsString("/prioridades/" + arquivada + "/excluir")));
        mvc.perform(post("/prioridades/{id}/arquivar", PRIORIDADE_ID)).andExpect(status().is3xxRedirection());
        mvc.perform(post("/prioridades/{id}/desarquivar", arquivada)).andExpect(status().is3xxRedirection());
        mvc.perform(post("/prioridades/{id}/excluir", arquivada)).andExpect(status().is3xxRedirection());
        verify(prioridades).alterarStatus(PRIORIDADE_ID, true);
        verify(prioridades).alterarStatus(arquivada, false);
        verify(prioridades).excluir(arquivada);
    }

    @Test
    void prioridadeArquivadaApareceSomenteQuandoJaVinculada() throws Exception {
        var id = UUID.randomUUID();
        when(prioridades.listar()).thenReturn(List.of(new PrioridadeApi.Prioridade(PRIORIDADE_ID, "Alta", 2, true, 0)));
        when(application.buscar(id)).thenReturn(new EspecificacaoResponseDto(
                id, "Transporte", PRIORIDADE_ID, "Alta", "", null));
        mvc.perform(get("/especificacoes/abrirFormulario").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("value=\"" + PRIORIDADE_ID + "\""))));
        mvc.perform(get("/especificacoes/abrirFormulario/{id}", id).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Alta (arquivada)")))
                .andExpect(content().string(containsString("value=\"" + PRIORIDADE_ID + "\" selected=\"selected\"")));
    }

    @Test
    void cadastraEspecificacaoComPrioridade() throws Exception {
        var dto = new EspecificacaoRequestDto("Transporte", PRIORIDADE_ID, "Observação");
        var especificacao = new EspecificacaoResponseDto(UUID.randomUUID(), "Transporte",
                PRIORIDADE_ID, "Alta", "Observação", null);
        when(application.salvar(dto)).thenReturn(UUID.randomUUID());
        when(application.listar("Trans", false, 1))
                .thenReturn(new ResultadoPaginado<>(List.of(especificacao), 1, 10, 30, 3));

        mvc.perform(post("/especificacoes").header("HX-Request", "true")
                        .param("nome", dto.nome()).param("prioridade", PRIORIDADE_ID.toString())
                        .param("observacao", dto.observacao()).param("filtroNome", "Trans").param("paginaLista", "1"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"))
                .andExpect(content().string(containsString("hx-swap-oob=\"innerHTML\"")))
                .andExpect(content().string(containsString("id=\"especificacoes-lista\"")))
                .andExpect(content().string(containsString("name=\"filtroNome\" value=\"Trans\"")))
                .andExpect(content().string(containsString("name=\"paginaLista\" value=\"1\"")))
                .andExpect(content().string(containsString("Transporte")));
        verify(application).salvar(dto);
    }

    @Test
    void erroAoSalvarNaoAtualizaLista() throws Exception {
        var dto = new EspecificacaoRequestDto("Transporte", PRIORIDADE_ID, "");
        when(application.salvar(dto)).thenThrow(new EspecificacaoDuplicadaException());
        mvc.perform(post("/especificacoes").header("HX-Request", "true")
                        .param("nome", dto.nome()).param("prioridade", PRIORIDADE_ID.toString()).param("observacao", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Especificação com este nome já existe.")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))));
        verify(application, never()).listar("", false, 0);
    }

    @Test
    void informaQuandoSalvaMasNaoConsegueAtualizarLista() throws Exception {
        when(application.listar("", false, 0)).thenThrow(new ResourceAccessException("Indisponível"));
        mvc.perform(post("/especificacoes").header("HX-Request", "true")
                        .param("nome", "Transporte").param("prioridade", PRIORIDADE_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Especificação salva, mas não foi possível atualizar a lista.")))
                .andExpect(content().string(not(containsString("type=\"submit\""))));
    }

    @Test
    void recusaPrioridadeInvalidaSemErroNoServidor() throws Exception {
        mvc.perform(post("/especificacoes").header("HX-Request", "true")
                        .param("nome", "Transporte").param("prioridade", "Alta"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("is-invalid")));
    }

    @Test
    void abreFormularioDeEdicaoComPrioridadeSelecionada() throws Exception {
        var id = UUID.randomUUID();
        when(application.buscar(id)).thenReturn(new EspecificacaoResponseDto(
                id, "Transporte", PRIORIDADE_ID, "Alta", "", null));

        mvc.perform(get("/especificacoes/abrirFormulario/{id}", id).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-put=\"/especificacoes/" + id + "\"")))
                .andExpect(content().string(containsString("value=\"" + PRIORIDADE_ID + "\" selected=\"selected\"")));
    }

    @Test
    void editaPrioridadeDaEspecificacao() throws Exception {
        var id = UUID.randomUUID();
        var dto = new EspecificacaoRequestDto("Transporte", PRIORIDADE_ID, "");
        when(application.listar("Trans", false, 1))
                .thenReturn(new ResultadoPaginado<>(List.of(), 1, 10, 30, 3));
        mvc.perform(put("/especificacoes/{id}", id).header("HX-Request", "true")
                        .param("nome", dto.nome()).param("prioridade", PRIORIDADE_ID.toString())
                        .param("observacao", dto.observacao()).param("filtroNome", "Trans").param("paginaLista", "1"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"))
                .andExpect(content().string(containsString("hx-swap-oob=\"innerHTML\"")))
                .andExpect(content().string(containsString("name=\"paginaLista\" value=\"1\"")));
        verify(application).editar(id, dto);
    }
}
