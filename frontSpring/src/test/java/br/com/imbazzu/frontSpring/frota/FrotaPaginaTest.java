package br.com.imbazzu.frontSpring.frota;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.time.LocalTime;
import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import java.nio.charset.StandardCharsets;
import br.com.imbazzu.frontSpring.controller.dto.ResultadoPaginado;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class FrotaPaginaTest {
    @Autowired private MockMvc mvc;
    @MockitoBean private FrotaApi frota;
    @MockitoBean private MultaApi multas;
    private static final FrotaApi.FiltrosObservacoes SEM_FILTROS = new FrotaApi.FiltrosObservacoes("", null, null);

    @Test
    @WithMockUser(roles = "GESTAO")
    void renderizaVeiculosEVinculosNaPaginaDaFrota() throws Exception {
        var veiculoId = UUID.randomUUID();
        var motoristaId = UUID.randomUUID();
        when(frota.veiculos(false)).thenReturn(List.of(new FrotaApi.Veiculo(veiculoId, "ABC1D23",
                "12345678901", "Carro", true, UUID.randomUUID(), "Van", null, List.of())));
        when(frota.motoristas()).thenReturn(List.of(new MultaApi.MotoristaSugestao(motoristaId, "Ana Motorista")));
        when(frota.tipos()).thenReturn(List.of(new FrotaApi.TipoVeiculo(UUID.randomUUID(), "Van", 15)));

        String html = mvc.perform(get("/frota"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Cadastrar veículo")))
                .andExpect(content().string(containsString("ABC1D23")))
                .andExpect(content().string(containsString("id=\"nav-group-frota\" open=\"open\"")))
                .andExpect(content().string(containsString("href=\"/frota\" class=\"nav-link text-white active\"")))
                .andExpect(content().string(not(containsString("area-subnavegacao"))))
                .andExpect(content().string(containsString("href=\"/multas\"")))
                .andExpect(content().string(containsString("Ana Motorista")))
                .andExpect(content().string(containsString("Ver observações")))
                .andExpect(content().string(containsString("/frota/veiculos/" + veiculoId + "/observacoes")))
                .andExpect(content().string(containsString("hx-target=\"#modal\"")))
                .andReturn().getResponse().getContentAsString();
        int fimCartao = html.indexOf("</article>");
        int inicioModal = html.indexOf("id=\"veiculoModal-" + veiculoId + "\"");
        int fimFormularioVeiculo = html.indexOf("</form>", inicioModal);
        int formularioVinculo = html.indexOf("action=\"/frota/vinculos\"");
        int inicioHistorico = html.indexOf("id=\"historicoModal-" + veiculoId + "\"");
        assertTrue(fimCartao >= 0 && fimCartao < inicioModal);
        assertTrue(inicioModal < fimFormularioVeiculo && fimFormularioVeiculo < formularioVinculo
                && formularioVinculo < inicioHistorico);
    }

    @Test
    @WithMockUser(roles = "GESTAO")
    void tiposDeVeiculoFicamNaAreaDeFrota() throws Exception {
        mvc.perform(get("/veiculo"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"nav-group-frota\" open=\"open\"")))
                .andExpect(content().string(containsString("href=\"/veiculo\" class=\"nav-link text-white active\"")))
                .andExpect(content().string(not(containsString("area-subnavegacao"))))
                .andExpect(content().string(containsString("href=\"/frota\"")))
                .andExpect(content().string(containsString("href=\"/multas\"")));
    }

    @Test
    void exibeTodosMotoristasSugeridosNaMulta() throws Exception {
        var veiculoId = UUID.randomUUID();
        var primeiro = UUID.randomUUID();
        var segundo = UUID.randomUUID();
        when(frota.veiculos(false)).thenReturn(List.of(new FrotaApi.Veiculo(veiculoId, "ABC1D23",
                "12345678901", null, true, UUID.randomUUID(), "Van", null, List.of())));
        var categoriaId = UUID.randomUUID();
        when(frota.motoristas()).thenReturn(List.of(
                new MultaApi.MotoristaSugestao(primeiro, "Motorista Um"),
                new MultaApi.MotoristaSugestao(segundo, "Motorista Dois")));
        when(multas.listar(false)).thenReturn(List.of());
        when(frota.cidades()).thenReturn(List.of(new FrotaApi.Cidade(UUID.randomUUID(), "São Paulo", "SP")));
        when(multas.sugestoes(veiculoId, LocalDate.of(2035, 6, 10))).thenReturn(List.of(
                new MultaApi.MotoristaSugestao(primeiro, "Motorista Um"),
                new MultaApi.MotoristaSugestao(segundo, "Motorista Dois")));

        mvc.perform(get("/multas/sugestoes").param("veiculoId", veiculoId.toString()).param("data", "2035-06-10"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Motorista Um")))
                .andExpect(content().string(containsString("Motorista Dois")))
                .andExpect(content().string(containsString("sugestão")));
    }

    @Test
    @WithMockUser(roles = "GESTAO")
    void formularioDeMultaECatalogoTemFormulariosIndependentes() throws Exception {
        when(multas.tipificacoes()).thenReturn(List.of(new MultaApi.Tipificacao("745-5/0", "Excesso de velocidade")));
        String html = mvc.perform(get("/multas")).andExpect(status().isOk())
                .andExpect(content().string(containsString("data-descricao=\"Excesso de velocidade\"")))
                .andExpect(content().string(containsString("id=\"nav-group-frota\" open=\"open\"")))
                .andExpect(content().string(containsString("href=\"/multas\" class=\"nav-link text-white active\"")))
                .andExpect(content().string(not(containsString("area-subnavegacao"))))
                .andExpect(content().string(containsString("href=\"/frota\"")))
                .andExpect(content().string(containsString("/js/multas.js")))
                .andReturn().getResponse().getContentAsString();
        int inicioMulta = html.indexOf("id=\"novaMultaModal\"");
        int fechamentoFormulario = html.indexOf("</form>", inicioMulta);
        int inicioCatalogo = html.indexOf("id=\"tipificacoesModal\"");
        assertTrue(inicioMulta < fechamentoFormulario && fechamentoFormulario < inicioCatalogo);
        assertTrue(html.indexOf("name=\"codigo\"", inicioCatalogo) > inicioCatalogo);
    }

    @Test
    void enviaEncerramentoDeVinculo() throws Exception {
        var veiculo = UUID.randomUUID();
        var motorista = UUID.randomUUID();
        var inicio = LocalDate.now().minusDays(2);
        mvc.perform(post("/frota/vinculos/encerrar")
                .param("veiculoId", veiculo.toString())
                .param("motoristaId", motorista.toString())
                .param("inicioVigencia", inicio.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("sucesso", containsString("histórico foi preservado")));
        verify(frota).encerrar(veiculo, motorista, inicio, LocalDate.now());
    }

    @Test
    void registraObservacaoDeManutencao() throws Exception {
        var veiculo = UUID.randomUUID();
        var data = LocalDate.of(2035, 6, 10);
        mvc.perform(post("/frota/veiculos/{id}/observacoes", veiculo)
                        .param("data", data.toString())
                        .param("observacao", "Troca de óleo realizada"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/frota/veiculos/" + veiculo + "/observacoes"))
                .andExpect(flash().attribute("sucesso", "Observação registrada."));
        verify(frota).adicionarObservacao(veiculo, data, "Troca de óleo realizada");
    }

    @Test
    void mostraHistoricoEFormularioDeObservacoesEPermiteConsultarArquivado() throws Exception {
        var id = UUID.randomUUID();
        var observacao = new FrotaApi.Observacao(UUID.randomUUID(), LocalDate.of(2035, 6, 10),
                "Troca de óleo realizada");
        var veiculo = new FrotaApi.Veiculo(id, "ABC1234", "12345678901",
                "Van branca", true, null, "Van", null, List.of());
        when(frota.veiculos(false)).thenReturn(List.of(veiculo));
        when(frota.veiculos(true)).thenReturn(List.of(veiculo));
        when(frota.observacoes(id, 0, SEM_FILTROS)).thenReturn(new ResultadoPaginado<>(List.of(observacao), 0, 5, 6, 2));
        when(frota.observacoes(id, 1, SEM_FILTROS)).thenReturn(new ResultadoPaginado<>(
                List.of(new FrotaApi.Observacao(UUID.randomUUID(), LocalDate.of(2035, 6, 1), "Troca de pneus")),
                1, 5, 6, 2));

        mvc.perform(get("/frota/veiculos/{id}/observacoes", id).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("role=\"dialog\"")))
                .andExpect(content().string(containsString("Troca de óleo realizada")))
                .andExpect(content().string(containsString("10/06/2035")))
                .andExpect(content().string(containsString("Registrar observação")))
                .andExpect(content().string(containsString("Página 1 de 2")))
                .andExpect(content().string(containsString("Próxima")))
                .andExpect(content().string(containsString("hx-confirm=\"Excluir esta observação definitivamente?\"")))
                .andExpect(content().string(containsString("hx-post=\"/frota/veiculos/" + id + "/observacoes\"")));
        mvc.perform(get("/frota/veiculos/{id}/observacoes", id).header("HX-Request", "true")
                        .param("pagina", "1").param("somenteHistorico", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Troca de pneus")))
                .andExpect(content().string(not(containsString("Troca de óleo realizada"))))
                .andExpect(content().string(containsString("Página 2 de 2")))
                .andExpect(content().string(containsString("Anterior")))
                .andExpect(content().string(not(containsString("Registrar observação"))));
        verify(frota).observacoes(id, 1, SEM_FILTROS);
        mvc.perform(get("/frota/veiculos/{id}/observacoes", id).param("arquivados", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("O histórico permanece disponível para consulta")))
                .andExpect(content().string(containsString("Troca de óleo realizada")))
                .andExpect(content().string(not(containsString("role=\"dialog\""))))
                .andExpect(content().string(not(containsString("Registrar observação"))))
                .andExpect(content().string(not(containsString("hx-confirm=\"Excluir esta observação"))));
    }

    @Test
    void filtrosSaoPreservadosNaPaginacaoEExclusao() throws Exception {
        var id = UUID.randomUUID();
        var registro = new FrotaApi.Observacao(UUID.randomUUID(), LocalDate.of(2035, 6, 10), "Troca de pneus");
        var filtros = new FrotaApi.FiltrosObservacoes("pneus", LocalDate.of(2035, 6, 1), LocalDate.of(2035, 6, 30));
        when(frota.veiculos(false)).thenReturn(List.of(new FrotaApi.Veiculo(id, "ABC1234",
                "12345678901", null, true, null, null, null, List.of())));
        when(frota.observacoes(id, 0, filtros)).thenReturn(new ResultadoPaginado<>(List.of(registro), 0, 5, 6, 2));
        mvc.perform(get("/frota/veiculos/{id}/observacoes", id).header("HX-Request", "true")
                        .param("somenteHistorico", "true").param("busca", "pneus")
                        .param("inicio", "2035-06-01").param("fim", "2035-06-30"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("busca=pneus")))
                .andExpect(content().string(containsString("inicio=2035-06-01")))
                .andExpect(content().string(containsString("name=\"busca\" value=\"pneus\"")))
                .andExpect(content().string(containsString(registro.id() + "/excluir")))
                .andExpect(content().string(not(containsString("Registrar observação"))));
        verify(frota).observacoes(id, 0, filtros);
    }

    @Test
    void exclusaoHtmxVoltaParaPaginaValidaEMantemFiltro() throws Exception {
        var id = UUID.randomUUID();
        var registroId = UUID.randomUUID();
        var filtros = new FrotaApi.FiltrosObservacoes("pneus", null, null);
        when(frota.veiculos(false)).thenReturn(List.of(new FrotaApi.Veiculo(id, "ABC1234",
                "12345678901", null, true, null, null, null, List.of())));
        when(frota.observacoes(id, 1, filtros)).thenReturn(new ResultadoPaginado<>(List.of(), 1, 5, 5, 1));
        when(frota.observacoes(id, 0, filtros)).thenReturn(new ResultadoPaginado<>(
                List.of(new FrotaApi.Observacao(UUID.randomUUID(), LocalDate.of(2035, 6, 1), "Pneus restantes")),
                0, 5, 5, 1));
        mvc.perform(post("/frota/veiculos/{id}/observacoes/{observacaoId}/excluir", id, registroId)
                        .header("HX-Request", "true").param("pagina", "1").param("busca", "pneus"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Observação excluída.")))
                .andExpect(content().string(containsString("Pneus restantes")))
                .andExpect(content().string(containsString("name=\"busca\" value=\"pneus\"")))
                .andExpect(content().string(not(containsString("Registrar observação"))));
        verify(frota).excluirObservacao(id, registroId);
        verify(frota).observacoes(id, 0, filtros);
    }

    @Test
    void exclusaoSemHtmxRedirecionaComFiltrosEFalhaHtmxExibeErro() throws Exception {
        var id = UUID.randomUUID();
        var registroId = UUID.randomUUID();
        var filtros = new FrotaApi.FiltrosObservacoes("pneus", null, null);
        when(frota.veiculos(false)).thenReturn(List.of(new FrotaApi.Veiculo(id, "ABC1234",
                "12345678901", null, true, null, null, null, List.of())));
        when(frota.observacoes(id, 0, filtros)).thenReturn(new ResultadoPaginado<>(List.of(), 0, 5, 0, 0));
        doThrow(HttpClientErrorException.create(HttpStatus.BAD_REQUEST, "Bad Request", HttpHeaders.EMPTY,
                "{\"message\":\"Não foi possível excluir\"}".getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8))
                .when(frota).excluirObservacao(id, registroId);
        mvc.perform(post("/frota/veiculos/{id}/observacoes/{observacaoId}/excluir", id, registroId)
                        .header("HX-Request", "true").param("busca", "pneus"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Não foi possível excluir")))
                .andExpect(content().string(not(containsString("Observação excluída."))));
        mvc.perform(post("/frota/veiculos/{id}/observacoes/{observacaoId}/excluir", id, registroId)
                        .param("busca", "pneus").param("pagina", "1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/frota/veiculos/" + id + "/observacoes?pagina=1&busca=pneus"))
                .andExpect(flash().attribute("erroHistorico", "Não foi possível excluir"));
    }

    @Test
    void intervaloDeFiltroInvalidoExibeErroSemConsultarApi() throws Exception {
        var id = UUID.randomUUID();
        when(frota.veiculos(false)).thenReturn(List.of(new FrotaApi.Veiculo(id, "ABC1234",
                "12345678901", null, true, null, null, null, List.of())));
        mvc.perform(get("/frota/veiculos/{id}/observacoes", id).header("HX-Request", "true")
                        .param("somenteHistorico", "true").param("inicio", "2035-06-30").param("fim", "2035-06-01"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("A data inicial não pode ser posterior à data final.")));
        verify(frota).veiculos(false);
        org.mockito.Mockito.verifyNoMoreInteractions(frota);
    }

    @Test
    void falhaNoRegistroHtmxPreservaTextoEExibeErroNoFormulario() throws Exception {
        var id = UUID.randomUUID();
        var data = LocalDate.of(2035, 6, 10);
        when(frota.veiculos(false)).thenReturn(List.of(new FrotaApi.Veiculo(id, "ABC1234",
                "12345678901", null, true, null, null, null, List.of())));
        when(frota.observacoes(id, 0, SEM_FILTROS)).thenReturn(new ResultadoPaginado<>(List.of(), 0, 5, 0, 0));
        doThrow(HttpClientErrorException.create(HttpStatus.BAD_REQUEST, "Bad Request", HttpHeaders.EMPTY,
                "{\"message\":\"Não foi possível registrar\"}".getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8))
                .when(frota).adicionarObservacao(id, data, "Troca de pneus");
        mvc.perform(post("/frota/veiculos/{id}/observacoes", id)
                        .header("HX-Request", "true").param("data", data.toString())
                        .param("observacao", "Troca de pneus"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Não foi possível registrar")))
                .andExpect(content().string(containsString("Troca de pneus")))
                .andExpect(content().string(containsString("2035-06-10")));
        mvc.perform(post("/frota/veiculos/{id}/observacoes", id)
                        .param("data", data.toString()).param("observacao", "Troca de pneus"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/frota/veiculos/" + id + "/observacoes"))
                .andExpect(flash().attribute("textoObservacao", "Troca de pneus"))
                .andExpect(flash().attribute("dataObservacao", data))
                .andExpect(flash().attribute("erro", "Não foi possível registrar"));
    }

    @Test
    void registroHtmxAtualizaHistoricoComConfirmacao() throws Exception {
        var id = UUID.randomUUID();
        var data = LocalDate.of(2035, 6, 10);
        var observacao = new FrotaApi.Observacao(UUID.randomUUID(), data, "Troca de pneus");
        when(frota.veiculos(false)).thenReturn(List.of(new FrotaApi.Veiculo(id, "ABC1234",
                "12345678901", null, true, null, null, null, List.of())));
        when(frota.observacoes(id, 0, SEM_FILTROS)).thenReturn(new ResultadoPaginado<>(List.of(observacao), 0, 5, 1, 1));
        mvc.perform(post("/frota/veiculos/{id}/observacoes", id)
                        .header("HX-Request", "true").param("data", data.toString())
                        .param("observacao", "Troca de pneus"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Observação registrada.")))
                .andExpect(content().string(containsString("Troca de pneus")));
        verify(frota).adicionarObservacao(id, data, "Troca de pneus");
    }

    @Test
    void registroHtmxAtualizaHistoricoPorOobPreservandoFiltros() throws Exception {
        var id = UUID.randomUUID();
        var data = LocalDate.of(2035, 6, 10);
        var filtros = new FrotaApi.FiltrosObservacoes("pneus", LocalDate.of(2035, 6, 1),
                LocalDate.of(2035, 6, 30));
        var observacao = new FrotaApi.Observacao(UUID.randomUUID(), data, "Troca de pneus");
        when(frota.veiculos(false)).thenReturn(List.of(new FrotaApi.Veiculo(id, "ABC1234",
                "12345678901", null, true, null, null, null, List.of())));
        when(frota.observacoes(id, 0, filtros)).thenReturn(new ResultadoPaginado<>(List.of(observacao), 0, 5, 1, 1));
        mvc.perform(post("/frota/veiculos/{id}/observacoes", id)
                        .header("HX-Request", "true").param("data", data.toString())
                        .param("observacao", "Troca de pneus").param("busca", "pneus")
                        .param("inicio", "2035-06-01").param("fim", "2035-06-30"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"observacoes-formulario\"")))
                .andExpect(content().string(containsString("hx-swap-oob=\"outerHTML\"")))
                .andExpect(content().string(containsString("name=\"busca\" value=\"pneus\"")))
                .andExpect(content().string(containsString("Troca de pneus")));
        verify(frota).observacoes(id, 0, filtros);
    }

    @Test
    void vinculaHojeEExcluiPeloHistorico() throws Exception {
        var veiculo = UUID.randomUUID();
        var motorista = UUID.randomUUID();
        var inicio = LocalDate.now().minusDays(2);
        mvc.perform(post("/frota/vinculos").param("veiculoId", veiculo.toString())
                .param("motoristaId", motorista.toString()))
                .andExpect(status().is3xxRedirection());
        verify(frota).vincular(veiculo, motorista, LocalDate.now());
        mvc.perform(post("/frota/vinculos/excluir").param("veiculoId", veiculo.toString())
                .param("motoristaId", motorista.toString()).param("inicioVigencia", inicio.toString()))
                .andExpect(status().is3xxRedirection());
        verify(frota).excluirVinculo(veiculo, motorista, inicio);
    }

    @Test
    void identificaVinculoEncerradoNoHistorico() throws Exception {
        var veiculo = UUID.randomUUID();
        var motorista = UUID.randomUUID();
        var vinculo = new FrotaApi.Vinculo(motorista, "Ana", veiculo, "ABC1234",
                LocalDate.of(2020, 1, 1), LocalDate.of(2020, 1, 3));
        when(frota.veiculos(false)).thenReturn(List.of(new FrotaApi.Veiculo(veiculo, "ABC1234",
                "12345678901", null, true, null, null, null, List.of(vinculo))));
        mvc.perform(get("/frota")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Histórico de motoristas")))
                .andExpect(content().string(containsString("Encerrado")))
                .andExpect(content().string(containsString("Histórico de vínculos")))
                .andExpect(content().string(not(containsString("name=\"fimVigencia\""))))
                .andExpect(content().string(containsString("/frota/vinculos/excluir")));
    }

    @Test
    void exibeDesvinculacaoAtualEHistoricoDeVeiculoArquivado() throws Exception {
        var veiculo = UUID.randomUUID();
        var motorista = UUID.randomUUID();
        var vinculo = new FrotaApi.Vinculo(motorista, "Ana", veiculo, "ABC1234",
                LocalDate.now().minusDays(1), null);
        var dados = new FrotaApi.Veiculo(veiculo, "ABC1234", "12345678901",
                null, true, null, null, null, List.of(vinculo));
        when(frota.veiculos(false)).thenReturn(List.of(dados));
        when(frota.veiculos(true)).thenReturn(List.of(dados));
        String html = mvc.perform(get("/frota")).andExpect(status().isOk())
                .andExpect(content().string(containsString("/frota/vinculos/encerrar")))
                .andExpect(content().string(containsString("Desvincular")))
                .andReturn().getResponse().getContentAsString();
        int fimCartao = html.indexOf("</article>");
        int inicioModal = html.indexOf("id=\"veiculoModal-" + veiculo + "\"");
        int desvincular = html.indexOf("action=\"/frota/vinculos/encerrar\"");
        int botaoHistorico = html.indexOf("data-bs-target=\"#historicoModal-" + veiculo + "\"");
        int modalHistorico = html.indexOf("id=\"historicoModal-" + veiculo + "\"");
        assertTrue(fimCartao >= 0 && fimCartao < inicioModal && inicioModal < desvincular
                && desvincular < botaoHistorico && botaoHistorico < modalHistorico);
        mvc.perform(get("/frota").param("arquivados", "true")).andExpect(status().isOk())
                .andExpect(content().string(containsString("data-bs-target=\"#veiculoModal-" + veiculo + "\"")))
                .andExpect(content().string(containsString("data-bs-target=\"#historicoModal-" + veiculo + "\"")))
                .andExpect(content().string(containsString("id=\"historicoModal-" + veiculo + "\"")))
                .andExpect(content().string(containsString("/frota/vinculos/excluir")))
                .andExpect(content().string(not(containsString("/frota/vinculos/encerrar"))));
    }

    @Test
    void renderizaEEnviaEdicaoDeMulta() throws Exception {
        UUID id = UUID.randomUUID();
        UUID cidade = UUID.randomUUID();
        var multa = new MultaApi.Multa(id, null, null, null, "ABC1234", "12345678901",
                LocalDate.of(2035, 6, 10), LocalTime.of(14, 30), "São Paulo - SP", "Excesso",
                new BigDecimal("125.50"), cidade, "PAGA", null, "AUTO-1", "745-5/0", 4, null);
        when(multas.listar(false)).thenReturn(List.of(multa));
        mvc.perform(get("/multas")).andExpect(status().isOk())
                .andExpect(content().string(containsString("data-edit-url=\"/multas/" + id + "/editar\"")))
                .andExpect(content().string(containsString("data-auto=\"AUTO-1\"")));
        mvc.perform(post("/multas/{id}/editar", id).param("cidadeId", cidade.toString())
                .param("placa", "ABC1234").param("renavam", "12345678901")
                .param("data", "2035-06-10").param("hora", "14:30")
                .param("codigoInfracao", "745-5/0").param("numeroAuto", "AUTO-2")
                .param("pontos", "4").param("valor", "150.00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("sucesso", "Multa atualizada."));
        verify(multas).editar(id, new MultaApi.MultaRequest(null, null, cidade, "ABC1234", "12345678901",
                LocalDate.of(2035, 6, 10), LocalTime.of(14, 30), "745-5/0", new BigDecimal("150.00"),
                "AUTO-2", 4, null));
    }
}
