package br.com.imbazzu.frontSpring.frota;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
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

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class FrotaPaginaTest {
    @Autowired private MockMvc mvc;
    @MockitoBean private FrotaApi frota;
    @MockitoBean private MultaApi multas;

    @Test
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
                .andExpect(content().string(containsString("Ana Motorista")))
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
    void formularioDeMultaECatalogoTemFormulariosIndependentes() throws Exception {
        when(multas.tipificacoes()).thenReturn(List.of(new MultaApi.Tipificacao("745-5/0", "Excesso de velocidade")));
        String html = mvc.perform(get("/multas")).andExpect(status().isOk())
                .andExpect(content().string(containsString("data-descricao=\"Excesso de velocidade\"")))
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
