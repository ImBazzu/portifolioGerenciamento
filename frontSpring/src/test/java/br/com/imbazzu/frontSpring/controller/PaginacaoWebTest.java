package br.com.imbazzu.frontSpring.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.http.HttpStatus;

import br.com.imbazzu.frontSpring.controller.dto.ResultadoPaginado;
import br.com.imbazzu.frontSpring.especificacao.core.porta.in.EspecificacaoApplicationPorta;
import br.com.imbazzu.frontSpring.lista.core.porta.in.ListaApplicationPorta;
import br.com.imbazzu.frontSpring.localidade.core.porta.in.LocalidadeApplicationPorta;
import br.com.imbazzu.frontSpring.localidade.core.dto.CidadeResponseDto;
import br.com.imbazzu.frontSpring.localidade.core.dto.CidadeArquivadoResponseDto;
import br.com.imbazzu.frontSpring.localidade.core.dto.DestinoRequestDto;
import br.com.imbazzu.frontSpring.localidade.core.dto.CidadeRequestDto;
import br.com.imbazzu.frontSpring.localidade.core.excecoes.LocalidadeDuplicadaException;
import br.com.imbazzu.frontSpring.veiculo.core.porta.in.VeiculoApplicationPorta;
import br.com.imbazzu.frontSpring.veiculo.core.dto.TipoVeiculoRequestDto;
import br.com.imbazzu.frontSpring.veiculo.core.dto.TipoVeiculoResponseDto;
import br.com.imbazzu.frontSpring.veiculo.core.dto.TipoVeiculoArquivadoResponseDto;
import br.com.imbazzu.frontSpring.veiculo.core.excecoes.VeiculoDuplicadoException;
import br.com.imbazzu.frontSpring.veiculo.core.excecoes.VeiculoNaoEncontradoException;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class PaginacaoWebTest {
    private static final UUID CIDADE = UUID.fromString("00000000-0000-0000-0000-000000000123");
    private static final String BUSCA = "__PAGINA__";
    @Autowired private MockMvc mvc;
    @MockitoBean private LocalidadeApplicationPorta localidades;
    @MockitoBean private ListaApplicationPorta listas;
    @MockitoBean private VeiculoApplicationPorta veiculos;
    @MockitoBean private EspecificacaoApplicationPorta especificacoes;

    @BeforeEach
    void prepararPaginas() {
        when(localidades.listarCidades(BUSCA, 3)).thenReturn(pagina(3, 100));
        when(localidades.listarCidadesArquivadas(BUSCA, 3)).thenReturn(pagina(3, 100));
        when(localidades.listarDestinos(CIDADE, BUSCA, 3)).thenReturn(pagina(3, 100));
        when(localidades.listarDestinosArquivados(CIDADE, BUSCA, 3)).thenReturn(pagina(3, 100));
        when(listas.listarAtivas(BUSCA, 3)).thenReturn(pagina(3, 100));
        when(listas.listarArquivadas(BUSCA, 3)).thenReturn(pagina(3, 100));
        when(veiculos.listar(BUSCA, 3)).thenReturn(pagina(3, 100));
        when(veiculos.listarArquivados(BUSCA, 3)).thenReturn(pagina(3, 100));
        when(especificacoes.listar(BUSCA, false, 3)).thenReturn(pagina(3, 100));
        when(especificacoes.listar(BUSCA, true, 3)).thenReturn(pagina(3, 100));
    }

    @ParameterizedTest
    @MethodSource("tabelas")
    void navegaPreservandoBuscaEContexto(String caminho, String parametro, String extra, String alvo) throws Exception {
        String query = parametro + "=__PAGINA__"
                + (caminho.equals("/especificacoes/listar") ? "&amp;arquivadas=" + extra : "");
        mvc.perform(get(caminho).param(parametro, BUSCA).param("pagina", "3")
                        .queryParam("arquivadas", extra).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-get=\"" + caminho + "?" + query + "&amp;pagina=0\"")))
                .andExpect(content().string(containsString("hx-get=\"" + caminho + "?" + query + "&amp;pagina=3\"")))
                .andExpect(content().string(containsString("hx-get=\"" + caminho + "?" + query + "&amp;pagina=99\"")))
                .andExpect(content().string(containsString("aria-current=\"page\"")))
                .andExpect(content().string(containsString("hx-target=\"" + alvo + "\"")))
                .andExpect(content().string(not(containsString("pagina=50"))));
    }

    static Stream<Arguments> tabelas() {
        String cidade = "/localidade/" + CIDADE + "/destinos";
        return Stream.of(
                Arguments.of("/localidade/listar", "busca", "false", "#cidadesAtivasContainer"),
                Arguments.of("/localidade/listarArquivado", "busca", "false", "#modal"),
                Arguments.of(cidade, "busca", "false", "#destinosContainer"),
                Arguments.of(cidade + "/arquivados", "busca", "false", "#destinosContainer"),
                Arguments.of("/listas/listar", "busca", "false", "#listasAtivasContainer"),
                Arguments.of("/listas/listarArquivadas", "busca", "false", "#modal"),
                Arguments.of("/veiculo/listar", "busca", "false", "#veiculosAtivosContainer"),
                Arguments.of("/veiculo/listarArquivado", "busca", "false", "#modal"),
                Arguments.of("/especificacoes/listar", "nome", "false", "#especificacoes-lista"),
                Arguments.of("/especificacoes/listar", "nome", "true", "#modal"));
    }

    @Test
    void primeiraEUltimaPaginaDesabilitamNavegacaoNosLimites() throws Exception {
        when(especificacoes.listar("Ana & João", false, 0)).thenReturn(pagina(0, 100));
        when(especificacoes.listar("Ana & João", false, 99)).thenReturn(pagina(99, 100));
        mvc.perform(get("/especificacoes/listar").param("nome", "Ana & João").param("pagina", "0")
                        .header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("nome=Ana%20%26%20Jo%C3%A3o")))
                .andExpect(content().string(containsString("pagina=99")))
                .andExpect(content().string(containsString("disabled=\"disabled\"")));
        mvc.perform(get("/especificacoes/listar").param("nome", "Ana & João").param("pagina", "99")
                        .header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("pagina=0")))
                .andExpect(content().string(containsString("disabled=\"disabled\"")));
        verify(especificacoes).listar("Ana & João", false, 99);
    }

    @Test
    void naoExibePaginacaoParaUmaPaginaOuNenhumResultado() throws Exception {
        when(especificacoes.listar("", false, 0)).thenReturn(pagina(0, 1));
        mvc.perform(get("/especificacoes/listar").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Páginas de especificações"))));
        when(especificacoes.listar("", false, 0)).thenReturn(pagina(0, 0));
        mvc.perform(get("/especificacoes/listar").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Páginas de especificações"))));
    }

    @Test
    void cadastrarDestinoAtualizaContagemDaCidadePorOob() throws Exception {
        var destino = new DestinoRequestDto(CIDADE, "Hospital");
        when(localidades.listarCidades(BUSCA, 3))
                .thenReturn(new ResultadoPaginado<>(List.of(new CidadeResponseDto(CIDADE, "Cidade", "BA", "01:00", 1)),
                        3, 10, 100, 10));
        when(localidades.salvarDestino(destino)).thenReturn(UUID.randomUUID());
        when(localidades.buscarCidade(CIDADE)).thenReturn(new CidadeResponseDto(CIDADE, "Cidade", "BA", "01:00", 2));
        mvc.perform(get("/localidade/listar").param("busca", BUSCA).param("pagina", "3").header("HX-Request", "true"))
                .andExpect(content().string(containsString("id=\"total-destinos-cidade-" + CIDADE + "\">1</td>")));
        mvc.perform(post("/localidade/destinos").header("HX-Request", "true")
                        .param("idCidade", CIDADE.toString()).param("nome", "Hospital"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"))
                .andExpect(content().string(containsString("id=\"destinosContainer\"")))
                .andExpect(content().string(containsString("id=\"total-destinos-cidade-" + CIDADE
                        + "\" hx-swap-oob=\"outerHTML\">2</td>")));
        verify(localidades).salvarDestino(destino);
    }

    @Test
    void cadastrarCidadeAtualizaTabelaPreservandoBuscaEPagina() throws Exception {
        when(localidades.listarCidades("Cidade", 2))
                .thenReturn(new ResultadoPaginado<>(List.of(new CidadeResponseDto(CIDADE, "Cidade", "BA", "01:05", 0)),
                        2, 10, 30, 3));
        mvc.perform(get("/localidade/abrirFormulario").header("HX-Request", "true"))
                .andExpect(content().string(containsString("hx-include=\"#cidadesAtivasContainer\"")));
        mvc.perform(post("/localidade").header("HX-Request", "true").param("nome", "Cidade")
                        .param("estado", "BA").param("tempoViagem", "01:05")
                        .param("busca", "Cidade").param("paginaLista", "2"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"))
                .andExpect(content().string(containsString("id=\"cidadesAtivasContainer\" hx-swap-oob=\"innerHTML\"")))
                .andExpect(content().string(containsString("value=\"Cidade\"")))
                .andExpect(content().string(containsString("name=\"paginaLista\" value=\"2\"")))
                .andExpect(content().string(containsString("01h 05m")));
        verify(localidades).salvarCidade(new CidadeRequestDto("Cidade", "BA", 1, 5));
    }

    @Test
    void editarCidadeAtualizaDetalhesETabelaPreservandoBuscaEPagina() throws Exception {
        var cidade = new CidadeResponseDto(CIDADE, "Cidade Atualizada", "BA", "01:05", 2);
        when(localidades.buscarCidade(CIDADE)).thenReturn(cidade);
        when(localidades.listarCidades("Cidade", 2))
                .thenReturn(new ResultadoPaginado<>(List.of(cidade), 2, 20, 45, 3));
        mvc.perform(get("/localidade/abrirFormulario/{id}", CIDADE).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-include=\"#cidadesAtivasContainer\"")));
        mvc.perform(put("/localidade/{id}", CIDADE).header("HX-Request", "true")
                        .param("nome", "Cidade Atualizada").param("estado", "BA").param("tempoViagem", "01:05")
                        .param("busca", "Cidade").param("paginaLista", "2"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"))
                .andExpect(content().string(containsString("id=\"detalhesLocalidade\"")))
                .andExpect(content().string(containsString("id=\"cidadesAtivasContainer\" hx-swap-oob=\"innerHTML\"")))
                .andExpect(content().string(containsString("Cidade Atualizada")))
                .andExpect(content().string(containsString("name=\"paginaLista\" value=\"2\"")))
                .andExpect(content().string(containsString("value=\"Cidade\"")));
        verify(localidades).editarCidade(CIDADE, new CidadeRequestDto("Cidade Atualizada", "BA", 1, 5));
    }

    @Test
    void arquivarCidadeAtualizaTabelaNaUltimaPaginaValida() throws Exception {
        when(localidades.listarCidades("Cidade", 2)).thenReturn(new ResultadoPaginado<>(List.of(), 2, 20, 40, 2));
        when(localidades.listarCidades("Cidade", 1)).thenReturn(new ResultadoPaginado<>(List.of(), 1, 20, 40, 2));
        mvc.perform(patch("/localidade/{id}/arquivar", CIDADE).header("HX-Request", "true")
                        .param("busca", "Cidade").param("paginaLista", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"cidadesAtivasContainer\" hx-swap-oob=\"innerHTML\"")))
                .andExpect(content().string(containsString("name=\"paginaLista\" value=\"1\"")))
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"));
        verify(localidades).arquivarCidade(CIDADE);
    }

    @Test
    void restaurarCidadeAtualizaListasComFiltrosIndependentes() throws Exception {
        var cidadeArquivada = new CidadeArquivadoResponseDto(UUID.randomUUID(), "Recife", "PE", "01:00", 0, java.time.LocalDate.now());
        when(localidades.listarCidadesArquivadas("Recife", 1))
                .thenReturn(new ResultadoPaginado<>(List.of(cidadeArquivada), 1, 20, 21, 2));
        when(localidades.listarCidades("Salvador", 2)).thenReturn(new ResultadoPaginado<>(List.of(), 2, 20, 41, 3));
        mvc.perform(patch("/localidade/{id}/desarquivar", CIDADE).header("HX-Request", "true")
                        .param("busca", "Salvador").param("paginaLista", "2")
                        .param("buscaArquivadas", "Recife").param("paginaArquivadas", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"cidadesAtivasContainer\" hx-swap-oob=\"innerHTML\"")))
                .andExpect(content().string(containsString("value=\"Recife\"")))
                .andExpect(content().string(containsString("value=\"Salvador\"")))
                .andExpect(content().string(containsString("name=\"paginaArquivadas\" value=\"1\"")))
                .andExpect(content().string(containsString("name=\"paginaLista\" value=\"2\"")));
        verify(localidades).desarquivarCidade(CIDADE);
    }

    @Test
    void falhaAposRestaurarCidadeNaoOfereceNovaRestauracao() throws Exception {
        when(localidades.listarCidadesArquivadas("", 0)).thenThrow(new ResourceAccessException("Indisponível"));
        mvc.perform(patch("/localidade/{id}/desarquivar", CIDADE).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Cidade restaurada, mas não foi possível atualizar as listas.")))
                .andExpect(content().string(not(containsString("Desarquivar"))));
        verify(localidades).desarquivarCidade(CIDADE);
    }

    @Test
    void erroAoRestaurarCidadeMantemTabelaArquivada() throws Exception {
        var cidade = new CidadeArquivadoResponseDto(CIDADE, "Recife", "PE", "01:00", 0, java.time.LocalDate.now());
        when(localidades.listarCidadesArquivadas("Recife", 0))
                .thenReturn(new ResultadoPaginado<>(List.of(cidade), 0, 20, 1, 1));
        doThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflito",
                org.springframework.http.HttpHeaders.EMPTY,
                "{\"message\":\"Não foi possível restaurar\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                java.nio.charset.StandardCharsets.UTF_8)).when(localidades).desarquivarCidade(CIDADE);
        mvc.perform(patch("/localidade/{id}/desarquivar", CIDADE).header("HX-Request", "true")
                        .param("buscaArquivadas", "Recife"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Não foi possível restaurar")))
                .andExpect(content().string(containsString("Recife")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))));
    }

    @Test
    void editarUltimaCidadeCorrespondenteExibePaginaAnterior() throws Exception {
        when(localidades.buscarCidade(CIDADE)).thenReturn(new CidadeResponseDto(CIDADE, "Nova", "BA", "01:05", 0));
        when(localidades.listarCidades("Cidade", 2)).thenReturn(new ResultadoPaginado<>(List.of(), 2, 20, 40, 2));
        when(localidades.listarCidades("Cidade", 1)).thenReturn(new ResultadoPaginado<>(List.of(), 1, 20, 40, 2));
        mvc.perform(put("/localidade/{id}", CIDADE).header("HX-Request", "true")
                        .param("nome", "Nova").param("estado", "BA").param("tempoViagem", "01:05")
                        .param("busca", "Cidade").param("paginaLista", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"paginaLista\" value=\"1\"")));
        verify(localidades).listarCidades("Cidade", 1);
    }

    @Test
    void editarCidadeArquivadaMantemDetalhesSemAtualizarTabelaAtiva() throws Exception {
        when(localidades.buscarCidadeArquivada(CIDADE)).thenReturn(new CidadeArquivadoResponseDto(
                CIDADE, "Cidade Arquivada", "BA", "01:05", 2, java.time.LocalDate.now()));
        mvc.perform(put("/localidade/{id}", CIDADE).header("HX-Request", "true")
                        .param("arquivado", "true").param("nome", "Cidade Arquivada")
                        .param("estado", "BA").param("tempoViagem", "01:05"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"))
                .andExpect(content().string(containsString("Cidade Arquivada")))
                .andExpect(content().string(containsString("Esta cidade está arquivada.")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))));
        verify(localidades).editarCidade(CIDADE, new CidadeRequestDto("Cidade Arquivada", "BA", 1, 5));
    }

    @Test
    void erroAoEditarCidadeMantemFormularioSemAtualizarTabela() throws Exception {
        doThrow(new LocalidadeDuplicadaException(CIDADE))
                .when(localidades).editarCidade(CIDADE, new CidadeRequestDto("Cidade", "BA", 1, 5));
        mvc.perform(put("/localidade/{id}", CIDADE).header("HX-Request", "true")
                        .param("nome", "Cidade").param("estado", "BA").param("tempoViagem", "01:05"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"))
                .andExpect(content().string(containsString("Já existe uma cidade com este nome.")))
                .andExpect(content().string(containsString("value=\"Cidade\"")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))));
    }

    @Test
    void falhaNaConsultaAposEditarCidadeInformaOperacaoConcluida() throws Exception {
        when(localidades.buscarCidade(CIDADE)).thenThrow(new ResourceAccessException("Indisponível"));
        mvc.perform(put("/localidade/{id}", CIDADE).header("HX-Request", "true")
                        .param("nome", "Cidade").param("estado", "BA").param("tempoViagem", "01:05"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Cidade atualizada, mas não foi possível atualizar a página.")))
                .andExpect(content().string(not(containsString("type=\"submit\""))));
        verify(localidades).editarCidade(CIDADE, new CidadeRequestDto("Cidade", "BA", 1, 5));
    }

    @Test
    void cidadeDuplicadaMantemFormularioSemAtualizarTabela() throws Exception {
        doThrow(new LocalidadeDuplicadaException(CIDADE))
                .when(localidades).salvarCidade(new CidadeRequestDto("Cidade", "BA", 1, 5));
        mvc.perform(post("/localidade").header("HX-Request", "true").param("nome", "Cidade")
                        .param("estado", "BA").param("tempoViagem", "01:05"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Já existe uma cidade com este nome.")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))))
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"));
    }

    @Test
    void avisaQuandoCidadeFoiSalvaMasListaEstaIndisponivel() throws Exception {
        when(localidades.listarCidades("", 0)).thenThrow(new ResourceAccessException("Indisponível"));
        mvc.perform(post("/localidade").header("HX-Request", "true").param("nome", "Cidade")
                        .param("estado", "BA").param("tempoViagem", "01:05"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Cidade salva, mas não foi possível atualizar a lista.")))
                .andExpect(content().string(not(containsString("type=\"submit\""))));
        verify(localidades).salvarCidade(new CidadeRequestDto("Cidade", "BA", 1, 5));
    }

    @Test
    void cadastrarDestinoDuplicadoMantemFormularioSemOob() throws Exception {
        when(localidades.salvarDestino(new DestinoRequestDto(CIDADE, "Hospital")))
                .thenThrow(new LocalidadeDuplicadaException(UUID.randomUUID()));
        mvc.perform(post("/localidade/destinos").header("HX-Request", "true")
                        .param("idCidade", CIDADE.toString()).param("nome", "Hospital"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Já existe um destino com este nome nesta cidade.")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))))
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"));
    }

    @Test
    void informaQuandoDestinoFoiSalvoMasCidadeNaoPodeSerAtualizada() throws Exception {
        when(localidades.buscarCidade(CIDADE)).thenThrow(new ResourceAccessException("Indisponível"));
        mvc.perform(post("/localidade/destinos").header("HX-Request", "true")
                        .param("idCidade", CIDADE.toString()).param("nome", "Hospital"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Destino salvo, mas não foi possível atualizar a cidade.")))
                .andExpect(content().string(not(containsString("type=\"submit\""))));
        verify(localidades).salvarDestino(new DestinoRequestDto(CIDADE, "Hospital"));
    }

    @Test
    void falhaNaEdicaoDeDestinoNaoDisparaAtualizacaoDaTabela() throws Exception {
        var id = UUID.randomUUID();
        doThrow(new LocalidadeDuplicadaException(id)).when(localidades).editarDestino(id, "Hospital");
        mvc.perform(put("/localidade/destinos/{id}", id).header("HX-Request", "true")
                        .param("idCidade", CIDADE.toString()).param("nome", "Hospital"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Já existe um destino com este nome nesta cidade.")))
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"));
    }

    @Test
    void editarDestinoRetornaDetalhesSemRecarregarTabelaDeCidades() throws Exception {
        var id = UUID.randomUUID();
        when(localidades.buscarCidade(CIDADE)).thenReturn(new CidadeResponseDto(CIDADE, "Cidade", "BA", "01:00", 2));
        mvc.perform(put("/localidade/destinos/{id}", id).header("HX-Request", "true")
                        .param("idCidade", CIDADE.toString()).param("nome", "Hospital"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"destinosContainer\"")))
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"));
        verify(localidades).editarDestino(id, "Hospital");
    }

    @Test
    void cadastrarTipoDeVeiculoAtualizaTabelaPreservandoBuscaEPagina() throws Exception {
        var tipo = new TipoVeiculoResponseDto(UUID.randomUUID(), "Van", 15);
        when(veiculos.listar("Van", 2))
                .thenReturn(new ResultadoPaginado<>(List.of(tipo), 2, 10, 30, 3));
        mvc.perform(get("/veiculo/abrirFormulario").header("HX-Request", "true"))
                .andExpect(content().string(containsString("hx-include=\"#veiculosAtivosContainer\"")));
        mvc.perform(post("/veiculo").header("HX-Request", "true").param("nome", "Van")
                        .param("capacidade", "15").param("busca", "Van").param("paginaLista", "2"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"))
                .andExpect(content().string(containsString("id=\"veiculosAtivosContainer\" hx-swap-oob=\"innerHTML\"")))
                .andExpect(content().string(containsString("name=\"busca\"")))
                .andExpect(content().string(containsString("value=\"Van\"")))
                .andExpect(content().string(containsString("name=\"paginaLista\" value=\"2\"")))
                .andExpect(content().string(containsString("15 assentos")));
        verify(veiculos).salvar(new TipoVeiculoRequestDto("Van", 15));
        verify(veiculos).listar("Van", 2);
    }

    @Test
    void carregarVeiculosOcorreNoContainerEListaNaoRepeteCarga() throws Exception {
        when(veiculos.listar("", 0)).thenReturn(pagina(0, 0));
        mvc.perform(get("/veiculo"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-trigger=\"load\"")))
                .andExpect(content().string(containsString("Carregando veículos...")));
        mvc.perform(get("/veiculo/listar").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-trigger=\"keyup changed delay:300ms, listar-ativos from:body\"")))
                .andExpect(content().string(not(containsString("hx-trigger=\"load"))));
    }

    @Test
    void editarTipoDeVeiculoAtualizaDetalhesETabelaPreservandoBuscaEPagina() throws Exception {
        var id = UUID.randomUUID();
        var tipo = new TipoVeiculoResponseDto(id, "Van", 15);
        when(veiculos.buscar(id)).thenReturn(tipo);
        when(veiculos.buscarHistorico(id)).thenReturn(List.of());
        when(veiculos.listar("Van", 2)).thenReturn(new ResultadoPaginado<>(List.of(tipo), 2, 20, 45, 3));
        mvc.perform(get("/veiculo/abrirFormulario/{id}", id).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-include=\"#veiculosAtivosContainer\"")));
        mvc.perform(put("/veiculo/{id}", id).header("HX-Request", "true")
                        .param("nome", "Van").param("capacidade", "15")
                        .param("busca", "Van").param("paginaLista", "2"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"))
                .andExpect(content().string(containsString("id=\"conteudoModalDetalhes\"")))
                .andExpect(content().string(containsString("id=\"veiculosAtivosContainer\" hx-swap-oob=\"innerHTML\"")))
                .andExpect(content().string(containsString("name=\"paginaLista\" value=\"2\"")))
                .andExpect(content().string(containsString("value=\"Van\"")))
                .andExpect(content().string(containsString("15 assentos")));
        verify(veiculos).editar(id, new TipoVeiculoRequestDto("Van", 15));
    }

    @Test
    void editarUltimoVeiculoCorrespondenteExibePaginaAnterior() throws Exception {
        var id = UUID.randomUUID();
        when(veiculos.buscar(id)).thenReturn(new TipoVeiculoResponseDto(id, "Onibus", 40));
        when(veiculos.buscarHistorico(id)).thenReturn(List.of());
        when(veiculos.listar("Van", 2)).thenReturn(new ResultadoPaginado<>(List.of(), 2, 20, 40, 2));
        when(veiculos.listar("Van", 1)).thenReturn(new ResultadoPaginado<>(List.of(), 1, 20, 40, 2));
        mvc.perform(put("/veiculo/{id}", id).header("HX-Request", "true")
                        .param("nome", "Onibus").param("capacidade", "40")
                        .param("busca", "Van").param("paginaLista", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"paginaLista\" value=\"1\"")));
        verify(veiculos).listar("Van", 1);
    }

    @Test
    void editarVeiculoArquivadoMantemDetalhesSemAtualizarTabelaAtiva() throws Exception {
        var id = UUID.randomUUID();
        when(veiculos.buscarArquivado(id)).thenReturn(new TipoVeiculoArquivadoResponseDto(
                id, "Van", 15, java.time.LocalDate.now()));
        when(veiculos.buscarHistorico(id)).thenReturn(List.of());
        mvc.perform(put("/veiculo/{id}", id).header("HX-Request", "true")
                        .param("arquivado", "true").param("nome", "Van").param("capacidade", "15"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"))
                .andExpect(content().string(containsString("Arquivado")))
                .andExpect(content().string(containsString("15 assentos")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))));
        verify(veiculos).editar(id, new TipoVeiculoRequestDto("Van", 15));
    }

    @Test
    void erroAoEditarVeiculoMantemContextoDeEdicao() throws Exception {
        var id = UUID.randomUUID();
        doThrow(new VeiculoDuplicadoException(id)).when(veiculos).editar(id, new TipoVeiculoRequestDto("Van", 15));
        mvc.perform(put("/veiculo/{id}", id).header("HX-Request", "true")
                        .param("nome", "Van").param("capacidade", "15"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"))
                .andExpect(content().string(containsString("Já existe um veículo cadastrado com este nome.")))
                .andExpect(content().string(containsString("hx-put=\"/veiculo/" + id + "?arquivado=false\"")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))));
    }

    @Test
    void veiculoNaoEncontradoNaEdicaoRetornaErroNoFormulario() throws Exception {
        var id = UUID.randomUUID();
        doThrow(new VeiculoNaoEncontradoException(id)).when(veiculos).editar(id, new TipoVeiculoRequestDto("Van", 15));
        mvc.perform(put("/veiculo/{id}", id).header("HX-Request", "true")
                        .param("nome", "Van").param("capacidade", "15"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Veículo não encontrado ou removido.")))
                .andExpect(content().string(containsString("hx-put=\"/veiculo/" + id + "?arquivado=false\"")));
    }

    @Test
    void falhaNaConsultaAposEditarVeiculoInformaOperacaoConcluida() throws Exception {
        var id = UUID.randomUUID();
        when(veiculos.buscar(id)).thenThrow(new ResourceAccessException("Indisponível"));
        mvc.perform(put("/veiculo/{id}", id).header("HX-Request", "true")
                        .param("nome", "Van").param("capacidade", "15"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tipo de veículo atualizado, mas não foi possível atualizar a página.")))
                .andExpect(content().string(not(containsString("type=\"submit\""))));
        verify(veiculos).editar(id, new TipoVeiculoRequestDto("Van", 15));
    }

    @Test
    void arquivarVeiculoAtualizaTabelaPreservandoBuscaEPagina() throws Exception {
        var id = UUID.randomUUID();
        var outro = new TipoVeiculoResponseDto(UUID.randomUUID(), "Van", 15);
        when(veiculos.buscar(id)).thenReturn(new TipoVeiculoResponseDto(id, "Van", 12));
        when(veiculos.buscarHistorico(id)).thenReturn(List.of());
        when(veiculos.listar("Van", 2)).thenReturn(new ResultadoPaginado<>(List.of(outro), 2, 20, 45, 3));
        mvc.perform(get("/veiculo/{id}/detalhes", id).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-include=\"#veiculosAtivosContainer\"")))
                .andExpect(content().string(containsString("hx-target=\"#modal\"")));
        mvc.perform(patch("/veiculo/{id}/arquivar", id).header("HX-Request", "true")
                        .param("busca", "Van").param("paginaLista", "2"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"))
                .andExpect(content().string(containsString("id=\"veiculosAtivosContainer\" hx-swap-oob=\"innerHTML\"")))
                .andExpect(content().string(containsString("name=\"paginaLista\" value=\"2\"")))
                .andExpect(content().string(containsString("value=\"Van\"")))
                .andExpect(content().string(containsString("15 assentos")))
                .andExpect(content().string(not(containsString("custom-modal-backdrop"))));
        verify(veiculos).arquivar(id);
    }

    @Test
    void arquivarUltimoVeiculoDaPaginaExibePaginaAnterior() throws Exception {
        var id = UUID.randomUUID();
        when(veiculos.listar("Van", 2)).thenReturn(new ResultadoPaginado<>(List.of(), 2, 20, 40, 2));
        when(veiculos.listar("Van", 1)).thenReturn(new ResultadoPaginado<>(List.of(), 1, 20, 40, 2));
        mvc.perform(patch("/veiculo/{id}/arquivar", id).header("HX-Request", "true")
                        .param("busca", "Van").param("paginaLista", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"paginaLista\" value=\"1\"")));
        verify(veiculos).listar("Van", 1);
    }

    @Test
    void erroAoArquivarVeiculoApareceNosDetalhes() throws Exception {
        var id = UUID.randomUUID();
        doThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflito",
                org.springframework.http.HttpHeaders.EMPTY,
                "{\"message\":\"Não foi possível arquivar\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                java.nio.charset.StandardCharsets.UTF_8)).when(veiculos).arquivar(id);
        mvc.perform(patch("/veiculo/{id}/arquivar", id).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(header().string("HX-Retarget", "#msgError"))
                .andExpect(header().string("HX-Reswap", "outerHTML"))
                .andExpect(content().string(containsString("Não foi possível arquivar")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))));
    }

    @Test
    void falhaDeComunicacaoNoArquivamentoNaoAfirmaResultado() throws Exception {
        var id = UUID.randomUUID();
        doThrow(new ResourceAccessException("Indisponível")).when(veiculos).arquivar(id);
        mvc.perform(patch("/veiculo/{id}/arquivar", id).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Não foi possível confirmar o arquivamento.")))
                .andExpect(content().string(not(containsString("Arquivar Veículo"))));
    }

    @Test
    void falhaNaConsultaAposArquivarVeiculoInformaOperacaoConcluida() throws Exception {
        var id = UUID.randomUUID();
        when(veiculos.listar("", 0)).thenThrow(new ResourceAccessException("Indisponível"));
        mvc.perform(patch("/veiculo/{id}/arquivar", id).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tipo de veículo arquivado, mas não foi possível atualizar a lista.")))
                .andExpect(content().string(not(containsString("Arquivar Veículo"))));
        verify(veiculos).arquivar(id);
    }

    @Test
    void restaurarVeiculoAtualizaAmbasListasComFiltrosIndependentes() throws Exception {
        var id = UUID.randomUUID();
        var arquivado = new TipoVeiculoArquivadoResponseDto(UUID.randomUUID(), "Onibus", 40, java.time.LocalDate.now());
        var ativo = new TipoVeiculoResponseDto(id, "Van", 15);
        when(veiculos.listarArquivados("Onibus", 1))
                .thenReturn(new ResultadoPaginado<>(List.of(arquivado), 1, 20, 30, 2));
        when(veiculos.listar("Van", 2)).thenReturn(new ResultadoPaginado<>(List.of(ativo), 2, 20, 45, 3));
        mvc.perform(patch("/veiculo/{id}/desarquivar", id).header("HX-Request", "true")
                        .param("busca", "Van").param("paginaLista", "2")
                        .param("buscaArquivados", "Onibus").param("paginaArquivados", "1"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"))
                .andExpect(content().string(containsString("id=\"veiculosAtivosContainer\" hx-swap-oob=\"innerHTML\"")))
                .andExpect(content().string(containsString("name=\"paginaLista\" value=\"2\"")))
                .andExpect(content().string(containsString("name=\"paginaArquivados\" value=\"1\"")))
                .andExpect(content().string(containsString("value=\"Onibus\"")))
                .andExpect(content().string(containsString("value=\"Van\"")))
                .andExpect(content().string(containsString("hx-include=\"#veiculosAtivosContainer, #modal\"")));
        verify(veiculos).desarquivar(id);
    }

    @Test
    void restaurarUltimoVeiculoArquivadoExibePaginaAnterior() throws Exception {
        var id = UUID.randomUUID();
        when(veiculos.listarArquivados("Van", 2)).thenReturn(new ResultadoPaginado<>(List.of(), 2, 20, 40, 2));
        when(veiculos.listarArquivados("Van", 1)).thenReturn(new ResultadoPaginado<>(List.of(), 1, 20, 40, 2));
        when(veiculos.listar("", 0)).thenReturn(pagina(0, 0));
        mvc.perform(patch("/veiculo/{id}/desarquivar", id).header("HX-Request", "true")
                        .param("buscaArquivados", "Van").param("paginaArquivados", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"paginaArquivados\" value=\"1\"")));
        verify(veiculos).listarArquivados("Van", 1);
    }

    @Test
    void erroAoRestaurarVeiculoMantemModalArquivado() throws Exception {
        var id = UUID.randomUUID();
        var arquivado = new TipoVeiculoArquivadoResponseDto(id, "Van", 15, java.time.LocalDate.now());
        when(veiculos.listarArquivados("Van", 0))
                .thenReturn(new ResultadoPaginado<>(List.of(arquivado), 0, 20, 1, 1));
        doThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflito",
                org.springframework.http.HttpHeaders.EMPTY,
                "{\"message\":\"Não foi possível restaurar\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                java.nio.charset.StandardCharsets.UTF_8)).when(veiculos).desarquivar(id);
        mvc.perform(patch("/veiculo/{id}/desarquivar", id).header("HX-Request", "true")
                        .param("buscaArquivados", "Van"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Não foi possível restaurar")))
                .andExpect(content().string(containsString("15 assentos")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))));
    }

    @Test
    void falhaNaConsultaAposRestaurarVeiculoInformaOperacaoConcluida() throws Exception {
        var id = UUID.randomUUID();
        when(veiculos.listarArquivados("", 0)).thenThrow(new ResourceAccessException("Indisponível"));
        mvc.perform(patch("/veiculo/{id}/desarquivar", id).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tipo de veículo restaurado, mas não foi possível atualizar as listas.")))
                .andExpect(content().string(not(containsString("Desarquivar"))));
        verify(veiculos).desarquivar(id);
    }

    @Test
    void tipoDeVeiculoDuplicadoMantemFormularioSemAtualizarLista() throws Exception {
        doThrow(new VeiculoDuplicadoException(UUID.randomUUID()))
                .when(veiculos).salvar(new TipoVeiculoRequestDto("Van", 15));
        mvc.perform(post("/veiculo").header("HX-Request", "true")
                        .param("nome", "Van").param("capacidade", "15"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Já existe um veículo cadastrado com este nome.")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))))
                .andExpect(header().doesNotExist("HX-Trigger-After-Settle"));
    }

    @Test
    void informaQuandoTipoDeVeiculoFoiSalvoMasListaEstaIndisponivel() throws Exception {
        when(veiculos.listar("", 0)).thenThrow(new ResourceAccessException("Indisponível"));
        mvc.perform(post("/veiculo").header("HX-Request", "true")
                        .param("nome", "Van").param("capacidade", "15"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tipo de veículo salvo, mas não foi possível atualizar a lista.")))
                .andExpect(content().string(not(containsString("type=\"submit\""))));
        verify(veiculos).salvar(new TipoVeiculoRequestDto("Van", 15));
    }

    private static <T> ResultadoPaginado<T> pagina(int atual, int total) {
        return new ResultadoPaginado<>(List.of(), atual, 10, total * 10, total);
    }
}
