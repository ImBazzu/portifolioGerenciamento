package br.com.imbazzu.frontSpring.lista.adpter.in.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.http.HttpStatus;

import br.com.imbazzu.frontSpring.controller.dto.ResultadoPaginado;
import br.com.imbazzu.frontSpring.lista.core.dto.ListaDetalheApiDto;
import br.com.imbazzu.frontSpring.lista.core.dto.ListaResponseDto;
import br.com.imbazzu.frontSpring.lista.core.dto.ListaRequestDto;
import br.com.imbazzu.frontSpring.lista.core.porta.in.ListaApplicationPorta;
import br.com.imbazzu.frontSpring.localidade.core.porta.in.LocalidadeApplicationPorta;
import br.com.imbazzu.frontSpring.prioridade.PrioridadeApi;
import br.com.imbazzu.frontSpring.veiculo.core.porta.in.VeiculoApplicationPorta;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class ListaPrioridadeWebTest {
    @Autowired private MockMvc mvc;
    @MockitoBean private ListaApplicationPorta listas;
    @MockitoBean private LocalidadeApplicationPorta localidades;
    @MockitoBean private VeiculoApplicationPorta veiculos;
    @MockitoBean private PrioridadeApi prioridades;

    @Test
    void cadastrarEEditarListasAtualizamTabelaComBuscaEPagina() throws Exception {
        var id = UUID.randomUUID();
        var lista = new ListaResponseDto(id, "Centro", "Atendimento", 2, 1, false,
                List.of(), List.of(), List.of(), List.of());
        when(listas.salvar(any())).thenReturn(id);
        when(listas.listarAtivas("Centro", 2))
                .thenReturn(new ResultadoPaginado<>(List.of(lista), 2, 10, 30, 3));
        for (var requisicao : List.of(post("/listas/salvar"), put("/listas/{id}", id))) {
            mvc.perform(requisicao.header("HX-Request", "true").param("nome", "Centro")
                            .param("descricao", "Atendimento").param("regrasJson", "{\"regrasCadastro\":[],\"regrasSeparacao\":[]}")
                            .param("busca", "Centro").param("paginaLista", "2"))
                    .andExpect(status().isOk())
                    .andExpect(header().doesNotExist("HX-Trigger-After-Settle"))
                    .andExpect(content().string(containsString("id=\"listasAtivasContainer\" hx-swap-oob=\"innerHTML\"")))
                    .andExpect(content().string(containsString("value=\"Centro\"")))
                    .andExpect(content().string(containsString("name=\"paginaLista\" value=\"2\"")))
                    .andExpect(content().string(containsString("Atendimento")));
        }
        verify(listas).salvar(new ListaRequestDto("Centro", "Atendimento"));
        verify(listas).editar(id, new ListaRequestDto("Centro", "Atendimento"));
    }

    @Test
    void falhaNaAtualizacaoDaTabelaInformaQueListaFoiSalva() throws Exception {
        when(listas.salvar(any())).thenReturn(UUID.randomUUID());
        when(listas.listarAtivas("", 0)).thenThrow(new ResourceAccessException("Indisponível"));
        mvc.perform(post("/listas/salvar").header("HX-Request", "true").param("nome", "Centro")
                        .param("regrasJson", "{\"regrasCadastro\":[],\"regrasSeparacao\":[]}"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Lista salva, mas não foi possível atualizar a tabela.")))
                .andExpect(content().string(not(containsString("type=\"submit\""))));
    }

    @Test
    void arquivarListaAtualizaTabelaPorOobComBuscaEPagina() throws Exception {
        var id = UUID.randomUUID();
        var restante = new ListaResponseDto(UUID.randomUUID(), "Centro restante", "", 0, 0, false,
                List.of(), List.of(), List.of(), List.of());
        when(listas.listarAtivas("Centro", 2))
                .thenReturn(new ResultadoPaginado<>(List.of(restante), 2, 20, 45, 3));
        mvc.perform(patch("/listas/{id}/arquivar", id).header("HX-Request", "true")
                        .param("busca", "Centro").param("paginaLista", "2"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"))
                .andExpect(content().string(containsString("id=\"listasAtivasContainer\" hx-swap-oob=\"innerHTML\"")))
                .andExpect(content().string(containsString("Centro restante")))
                .andExpect(content().string(containsString("value=\"Centro\"")))
                .andExpect(content().string(containsString("name=\"paginaLista\" value=\"2\"")));
        verify(listas).arquivar(id);
    }

    @Test
    void arquivarUltimoItemDaPaginaExibePaginaAnterior() throws Exception {
        var id = UUID.randomUUID();
        when(listas.listarAtivas("Centro", 2))
                .thenReturn(new ResultadoPaginado<>(List.of(), 2, 20, 40, 2));
        when(listas.listarAtivas("Centro", 1))
                .thenReturn(new ResultadoPaginado<>(List.of(), 1, 20, 40, 2));
        mvc.perform(patch("/listas/{id}/arquivar", id).header("HX-Request", "true")
                        .param("busca", "Centro").param("paginaLista", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"paginaLista\" value=\"1\"")));
        verify(listas).listarAtivas("Centro", 1);
    }

    @Test
    void erroAoArquivarListaMantemDetalhes() throws Exception {
        var id = UUID.randomUUID();
        var lista = new ListaResponseDto(id, "Centro", "", 0, 0, false,
                List.of(), List.of(), List.of(), List.of());
        when(listas.buscarAtiva(id)).thenReturn(lista);
        doThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflito",
                org.springframework.http.HttpHeaders.EMPTY,
                "{\"message\":\"Não foi possível arquivar\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                java.nio.charset.StandardCharsets.UTF_8)).when(listas).arquivar(id);
        mvc.perform(patch("/listas/{id}/arquivar", id).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Não foi possível arquivar")))
                .andExpect(content().string(containsString("Centro")))
                .andExpect(content().string(containsString("hx-include=\"#listasAtivasContainer\"")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))));
    }

    @Test
    void falhaNaConsultaAposArquivarListaInformaOperacaoConcluida() throws Exception {
        var id = UUID.randomUUID();
        when(listas.listarAtivas("", 0)).thenThrow(new ResourceAccessException("Indisponível"));
        mvc.perform(patch("/listas/{id}/arquivar", id).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Lista arquivada, mas não foi possível atualizar a tabela.")))
                .andExpect(content().string(not(containsString("Arquivar lista"))));
        verify(listas).arquivar(id);
    }

    @Test
    void restaurarListaAtualizaAmbasTabelasComFiltrosIndependentes() throws Exception {
        var id = UUID.randomUUID();
        var ativa = new ListaResponseDto(id, "Centro ativo", "", 0, 0, false,
                List.of(), List.of(), List.of(), List.of());
        var arquivada = new ListaResponseDto(UUID.randomUUID(), "Norte arquivado", "", 0, 0, true,
                List.of(), List.of(), List.of(), List.of());
        when(listas.listarAtivas("Centro", 1))
                .thenReturn(new ResultadoPaginado<>(List.of(ativa), 1, 20, 40, 2));
        when(listas.listarArquivadas("Norte", 2))
                .thenReturn(new ResultadoPaginado<>(List.of(arquivada), 2, 20, 60, 3));

        mvc.perform(patch("/listas/{id}/desarquivar", id).header("HX-Request", "true")
                        .param("busca", "Centro").param("paginaLista", "1")
                        .param("buscaArquivadas", "Norte").param("paginaArquivadas", "2"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"))
                .andExpect(content().string(containsString("id=\"listasAtivasContainer\" hx-swap-oob=\"innerHTML\"")))
                .andExpect(content().string(containsString("Centro ativo")))
                .andExpect(content().string(containsString("Norte arquivado")))
                .andExpect(content().string(matchesPattern("(?s).*name=\"buscaArquivadas\"\\s+value=\"Norte\".*")))
                .andExpect(content().string(containsString("name=\"paginaArquivadas\" value=\"2\"")))
                .andExpect(content().string(containsString("name=\"paginaLista\" value=\"1\"")))
                .andExpect(content().string(containsString("hx-include=\"#listasAtivasContainer, #modal\"")))
                .andExpect(content().string(containsString("hx-target=\"#modal\"")));
        verify(listas).desarquivar(id);
    }

    @Test
    void buscaDeArquivadasAceitaNomeDoCampoEPreservaLinksDePaginacao() throws Exception {
        when(listas.listarArquivadas("Norte", 0))
                .thenReturn(new ResultadoPaginado<>(List.of(), 0, 20, 40, 2));
        mvc.perform(get("/listas/listarArquivadas").header("HX-Request", "true")
                        .param("buscaArquivadas", "Norte"))
                .andExpect(status().isOk())
                .andExpect(content().string(matchesPattern("(?s).*name=\"buscaArquivadas\"\\s+value=\"Norte\".*")))
                .andExpect(content().string(containsString("busca=Norte&amp;pagina=1")));
    }

    @Test
    void restaurarUltimoItemDaPaginaArquivadaExibePaginaAnterior() throws Exception {
        var id = UUID.randomUUID();
        when(listas.listarAtivas("", 0))
                .thenReturn(new ResultadoPaginado<>(List.of(), 0, 20, 0, 0));
        when(listas.listarArquivadas("Norte", 2))
                .thenReturn(new ResultadoPaginado<>(List.of(), 2, 20, 40, 2));
        when(listas.listarArquivadas("Norte", 1))
                .thenReturn(new ResultadoPaginado<>(List.of(), 1, 20, 40, 2));
        mvc.perform(patch("/listas/{id}/desarquivar", id).header("HX-Request", "true")
                        .param("buscaArquivadas", "Norte").param("paginaArquivadas", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"paginaArquivadas\" value=\"1\"")));
        verify(listas).listarArquivadas("Norte", 1);
    }

    @Test
    void erroAoRestaurarListaMantemBuscaEExibeErroNoModal() throws Exception {
        var id = UUID.randomUUID();
        var arquivada = new ListaResponseDto(id, "Norte", "", 0, 0, true,
                List.of(), List.of(), List.of(), List.of());
        doThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflito",
                org.springframework.http.HttpHeaders.EMPTY,
                "{\"message\":\"Não foi possível restaurar\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                java.nio.charset.StandardCharsets.UTF_8)).when(listas).desarquivar(id);
        when(listas.listarArquivadas("Norte", 1))
                .thenReturn(new ResultadoPaginado<>(List.of(arquivada), 1, 20, 30, 2));
        mvc.perform(patch("/listas/{id}/desarquivar", id).header("HX-Request", "true")
                        .param("buscaArquivadas", "Norte").param("paginaArquivadas", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Não foi possível restaurar")))
                .andExpect(content().string(containsString("name=\"paginaArquivadas\" value=\"1\"")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))));
    }

    @Test
    void falhaNaConsultaAposRestaurarListaInformaOperacaoConcluida() throws Exception {
        var id = UUID.randomUUID();
        when(listas.listarArquivadas("", 0)).thenThrow(new ResourceAccessException("Indisponível"));
        mvc.perform(patch("/listas/{id}/desarquivar", id).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Lista restaurada, mas não foi possível atualizar as tabelas.")))
                .andExpect(content().string(not(containsString("Restaurar lista"))));
        verify(listas).desarquivar(id);
    }

    @Test
    void falhaDeComunicacaoNaRestauracaoNaoAfirmaResultado() throws Exception {
        var id = UUID.randomUUID();
        doThrow(new ResourceAccessException("Indisponível")).when(listas).desarquivar(id);
        mvc.perform(patch("/listas/{id}/desarquivar", id).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Não foi possível confirmar a restauração.")))
                .andExpect(content().string(not(containsString("Restaurar lista"))));
    }

    @Test
    void filtrosDasListasMantemBuscaNasTabelasAtivasEArquivadas() throws Exception {
        var vazia = new ResultadoPaginado<ListaResponseDto>(List.of(), 0, 10, 0, 0);
        when(listas.listarAtivas("Centro", 0)).thenReturn(vazia);
        when(listas.listarArquivadas("Centro", 0)).thenReturn(vazia);

        for (var caminho : List.of("/listas/listar", "/listas/listarArquivadas")) {
            mvc.perform(get(caminho).param("busca", "Centro").header("HX-Request", "true"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("value=\"Centro\"")))
                    .andExpect(content().string(containsString("hx-preserve=\"true\"")))
                    .andExpect(content().string(containsString("class=\"table table-hover align-middle mb-0\"")));
        }
    }

    @Test
    void separaPrioridadesAtivasDasArquivadasNoModal() throws Exception {
        var ativa = new PrioridadeApi.Prioridade(UUID.randomUUID(), "Ativa exemplo", 0, false, 3);
        var arquivada = new PrioridadeApi.Prioridade(UUID.randomUUID(), "Arquivada exemplo", 2, true, 1);
        when(prioridades.listar()).thenReturn(List.of(ativa, arquivada));
        when(prioridades.buscar(arquivada.id())).thenReturn(arquivada);

        mvc.perform(get("/prioridades"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Ativa exemplo")))
                .andExpect(content().string(not(containsString("Arquivada exemplo"))))
                .andExpect(content().string(containsString("hx-get=\"/prioridades/listarArquivadas\"")));
        mvc.perform(get("/prioridades/listarArquivadas").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Arquivada exemplo")))
                .andExpect(content().string(not(containsString("Ativa exemplo"))))
                .andExpect(content().string(containsString("/prioridades/" + arquivada.id() + "/desarquivar")))
                .andExpect(content().string(containsString("/prioridades/" + arquivada.id() + "/detalhes")));
        mvc.perform(get("/prioridades/{id}/detalhes", arquivada.id()).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-get=\"/prioridades/listarArquivadas\"")));
        mvc.perform(post("/prioridades/{id}/desarquivar", arquivada.id()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/prioridades"));
        verify(prioridades).alterarStatus(arquivada.id(), false);
    }

    @Test
    void apresentaEstadoVazioParaCadaLista() throws Exception {
        when(prioridades.listar()).thenReturn(List.of());
        mvc.perform(get("/prioridades"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nenhuma prioridade ativa encontrada.")));
        mvc.perform(get("/prioridades/listarArquivadas").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nenhuma prioridade arquivada encontrada.")));
    }

    @Test
    void tabelaExibeDadosEQuantidadeDeEspecificacoes() throws Exception {
        when(prioridades.listar()).thenReturn(List.of(
                new PrioridadeApi.Prioridade(UUID.randomUUID(), "Com busca", 2, false, 5),
                new PrioridadeApi.Prioridade(UUID.randomUUID(), "Sem busca", 0, false, 0)));
        mvc.perform(get("/prioridades"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<th>Máximo de acompanhantes</th>")))
                .andExpect(content().string(containsString("<th>Especificações vinculadas</th>")))
                .andExpect(content().string(not(containsString("<th>Busca na residência</th>"))))
                .andExpect(content().string(containsString("<td>2</td>")))
                .andExpect(content().string(containsString("<td>5</td>")))
                .andExpect(content().string(containsString("<td>0</td>")))
                .andExpect(content().string(not(containsString("<th>Status</th>"))));
    }

    @Test
    void paginasDeCadastroRenderizamCabecalhosEAcoes() throws Exception {
        when(prioridades.listar()).thenReturn(List.of());
        mvc.perform(get("/listas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<h1>Listas</h1>")))
                .andExpect(content().string(containsString("hx-get=\"/listas/abrirFormulario\"")));
        mvc.perform(get("/localidade"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<h1>Cidades e destinos</h1>")))
                .andExpect(content().string(containsString("hx-get=\"/localidade/abrirFormulario\"")));
        mvc.perform(get("/prioridades"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<h1>Prioridades</h1>")))
                .andExpect(content().string(containsString("hx-get=\"/prioridades/abrirFormulario\"")));
    }

    @Test
    void formulariosCompartilhadosConservamTitulosEFechamento() throws Exception {
        mvc.perform(get("/localidade/abrirFormulario").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Cadastrar cidade")))
                .andExpect(content().string(containsString("hx-get=\"/localidade/limpar-modal\"")));
        mvc.perform(get("/localidade/{id}/destinos/abrirFormulario", UUID.randomUUID())
                        .header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Cadastrar destino")))
                .andExpect(content().string(containsString("hx-get=\"/localidade/limpar-modal\"")));
        mvc.perform(get("/prioridades/abrirFormulario").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Cadastrar Prioridade")))
                .andExpect(content().string(containsString("hx-get=\"/prioridades/limpar-modal\"")));
        mvc.perform(get("/veiculo/abrirFormulario").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Cadastrar Veículo")))
                .andExpect(content().string(containsString("hx-get=\"/veiculo/limpar-modal\"")));
    }

    @Test
    void edicaoMostraPrioridadeCadastradaESelecionadaPorId() throws Exception {
        var id = UUID.randomUUID();
        var prioridade = UUID.randomUUID();
        var regra = new ListaDetalheApiDto.RegraCadastro(UUID.randomUUID(), List.of(), List.of(),
                List.of(prioridade.toString()), null, null, false, null, List.of(), 1);
        when(listas.buscarAtiva(id)).thenReturn(new ListaResponseDto(
                id, "Lista", "", 1, 0, false, List.of(), List.of(), List.of(regra), List.of()));
        when(prioridades.listar()).thenReturn(List.of(new PrioridadeApi.Prioridade(prioridade, "Especial", 2, false, 0)));
        when(localidades.listarCidades("", 0)).thenReturn(new ResultadoPaginado<>(List.of(), 0, 20, 0, 0));
        when(veiculos.listar("", 0)).thenReturn(new ResultadoPaginado<>(List.of(), 0, 20, 0, 0));

        mvc.perform(get("/listas/abrirFormulario/{id}", id).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-include=\"#listasAtivasContainer\"")))
                .andExpect(content().string(containsString("value=\"" + prioridade + "\" checked=\"checked\"")))
                .andExpect(content().string(containsString("Especial")));
    }

    @Test
    void prioridadeArquivadaPermaneceNaRegraExistenteMasNaoEmNovaRegra() throws Exception {
        var id = UUID.randomUUID();
        var prioridade = UUID.randomUUID();
        var regra = new ListaDetalheApiDto.RegraCadastro(UUID.randomUUID(), List.of(), List.of(),
                List.of(prioridade.toString()), null, null, false, null, List.of(), 1);
        when(listas.buscarAtiva(id)).thenReturn(new ListaResponseDto(
                id, "Lista", "", 1, 0, false, List.of(), List.of(), List.of(regra), List.of()));
        when(prioridades.listar()).thenReturn(List.of(new PrioridadeApi.Prioridade(prioridade, "Arquivada", 0, true, 0)));
        when(localidades.listarCidades("", 0)).thenReturn(new ResultadoPaginado<>(List.of(), 0, 20, 0, 0));
        when(veiculos.listar("", 0)).thenReturn(new ResultadoPaginado<>(List.of(), 0, 20, 0, 0));
        mvc.perform(get("/listas/abrirFormulario/{id}", id).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Arquivada (arquivada)")))
                .andExpect(content().string(containsString("value=\"" + prioridade + "\" checked=\"checked\"")));
        mvc.perform(get("/listas/abrirFormulario").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("value=\"" + prioridade + "\""))));
    }
}
