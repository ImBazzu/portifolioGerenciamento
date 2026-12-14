package br.com.imbazzu.secretariaTransporte.frota;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import br.com.imbazzu.secretariaTransporte.motorista.MotoristaService;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.RegraDeNegocioException;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.EntidadeNaoEncontradoException;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
        "api.security.token.secret=test-secret",
        "api.security.token.assinatura=test-signature",
        "api.security.origenspermitidas=http://localhost"
})
@AutoConfigureMockMvc(addFilters = false)
class FrotaIntegrationTest {
    @Container
    private static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.0");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    @Autowired private FrotaService frota;
    @Autowired private MotoristaService motoristas;
    @Autowired private ViagemFrotaService viagensFrota;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mvc;

    @Test
    @Transactional
    void sugereTodosMotoristasQueViajaramNoVeiculoNoMesmoDia() {
        var categoria = motoristas.salvarCategoria(null, "Frota teste");
        var primeiro = motoristas.salvar(null, "Motorista Um", "11987654321", categoria.id());
        var segundo = motoristas.salvar(null, "Motorista Dois", "11987654322", categoria.id());
        var veiculo = frota.salvarVeiculo(null, "ABC1D23", "12345678901", "Carro teste", true);
        var data = LocalDate.of(2035, 6, 10);
        frota.vincularMotorista(veiculo.id(), primeiro.id(), data);
        criarViagem(data, primeiro.id(), veiculo.id(), "00000000000000000000000000000091");
        criarViagem(data, segundo.id(), veiculo.id(), "00000000000000000000000000000092");

        var sugestoes = frota.sugerirMotoristas(veiculo.id(), data);

        assertEquals(2, sugestoes.size());
        assertTrue(sugestoes.stream().anyMatch(item -> item.id().equals(primeiro.id())));
        assertTrue(sugestoes.stream().anyMatch(item -> item.id().equals(segundo.id())));
    }

    @Test
    @Transactional
    void sugestoesUsamVeiculoRegistradoNaViagemNaoVinculoOuViagemAntiga() {
        var categoria = motoristas.salvarCategoria(null, "Histórico frota teste");
        var motorista = motoristas.salvar(null, "Motorista Histórico", "11987654323", categoria.id());
        var antigo = frota.salvarVeiculo(null, "ABC1234", "22345678901", null, true);
        var novo = frota.salvarVeiculo(null, "DEF1G23", "32345678901", null, true);
        var inicio = LocalDate.of(2036, 2, 1);
        var troca = inicio.plusDays(2);
        frota.vincularMotorista(antigo.id(), motorista.id(), inicio);
        frota.vincularMotorista(novo.id(), motorista.id(), troca);
        criarViagem(inicio.plusDays(1), motorista.id(), antigo.id(), "00000000000000000000000000000093");
        criarViagem(troca, motorista.id(), novo.id(), "00000000000000000000000000000094");
        criarViagem(troca.plusDays(1), motorista.id(), null, "00000000000000000000000000000095");

        assertEquals(motorista.id(), frota.sugerirMotoristas(antigo.id(), inicio.plusDays(1)).getFirst().id());
        assertTrue(frota.sugerirMotoristas(antigo.id(), troca).isEmpty());
        assertEquals(motorista.id(), frota.sugerirMotoristas(novo.id(), troca).getFirst().id());
        assertTrue(frota.sugerirMotoristas(novo.id(), troca.plusDays(1)).isEmpty());
    }

    @Test
    @Transactional
    void impedeExcluirMotoristaQuePossuiHistoricoDeFrota() {
        var categoria = motoristas.salvarCategoria(null, "Exclusão frota teste");
        var motorista = motoristas.salvar(null, "Motorista Vinculado", "11987654324", categoria.id());
        var veiculo = frota.salvarVeiculo(null, "GHI1J23", "42345678901", null, true);
        frota.vincularMotorista(veiculo.id(), motorista.id(), LocalDate.of(2037, 1, 1));

        assertThrows(RegraDeNegocioException.class, () -> motoristas.excluirMotorista(motorista.id()));
    }

    @Test
    @Transactional
    void observacoesDeManutencaoSaoListadasEPreservadasComoHistorico() throws Exception {
        var veiculo = frota.salvarVeiculo(null, "OBS1A23", "82345678901", "Carro teste", true);
        var outro = frota.salvarVeiculo(null, "OBS2A23", "92345678901", "Outro veículo", true);
        var data = LocalDate.of(2037, 3, 5);
        for (int i = 0; i < 12; i++) {
            frota.adicionarObservacao(veiculo.id(), data.plusDays(i), "Manutenção " + i);
        }
        frota.adicionarObservacao(outro.id(), data, "Outro veículo");

        var primeira = frota.listarObservacoes(veiculo.id(), 0, 5, "", null, null);
        var terceira = frota.listarObservacoes(veiculo.id(), 2, 5, "", null, null);
        assertEquals(12, primeira.totalElementos());
        assertEquals(3, primeira.totalPaginas());
        assertEquals(5, primeira.conteudo().size());
        assertEquals("Manutenção 11", primeira.conteudo().getFirst().observacao());
        assertEquals(2, terceira.conteudo().size());
        assertEquals("Manutenção 0", terceira.conteudo().getLast().observacao());
        mvc.perform(get("/frota/veiculos/{id}/observacoes", veiculo.id())
                        .param("pagina", "2").param("tamanho", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(12))
                .andExpect(jsonPath("$.totalPaginas").value(3))
                .andExpect(jsonPath("$.conteudo.length()").value(2))
                .andExpect(jsonPath("$.conteudo[1].observacao").value("Manutenção 0"));
        frota.arquivarVeiculo(veiculo.id(), true);
        assertEquals(12, frota.listarObservacoes(veiculo.id(), 0, 5, "", null, null).totalElementos());
        assertThrows(RegraDeNegocioException.class, () -> frota.excluirVeiculo(veiculo.id()));
    }

    @Test
    @Transactional
    void filtraHistoricoPorTextoEPeriodoSemMisturarVeiculos() throws Exception {
        var veiculo = frota.salvarVeiculo(null, "FIL1A23", "11345678901", null, true);
        var outro = frota.salvarVeiculo(null, "FIL2A23", "21345678901", null, true);
        var data = LocalDate.of(2037, 3, 5);
        frota.adicionarObservacao(veiculo.id(), data.minusDays(1), "Troca de óleo");
        frota.adicionarObservacao(veiculo.id(), data, "Troca de óleo 100%");
        frota.adicionarObservacao(veiculo.id(), data.plusDays(1), "TROCA DE ÓLEO");
        frota.adicionarObservacao(veiculo.id(), data.plusDays(1), "Troca de pneus");
        frota.adicionarObservacao(outro.id(), data, "Troca de óleo");

        mvc.perform(get("/frota/veiculos/{id}/observacoes", veiculo.id())
                        .param("busca", "ÓLEO").param("inicio", data.toString())
                        .param("fim", data.plusDays(1).toString()).param("tamanho", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(2))
                .andExpect(jsonPath("$.totalPaginas").value(2))
                .andExpect(jsonPath("$.conteudo[0].observacao").value("TROCA DE ÓLEO"));
        assertEquals(1, frota.listarObservacoes(veiculo.id(), 0, 5, "%", null, null).totalElementos());
        assertThrows(RegraDeNegocioException.class,
                () -> frota.listarObservacoes(veiculo.id(), 0, 5, "", data.plusDays(1), data));
    }

    @Test
    @Transactional
    void excluiSomenteObservacaoDoVeiculoAtivo() throws Exception {
        var veiculo = frota.salvarVeiculo(null, "EXC1A23", "31345678901", null, true);
        var outro = frota.salvarVeiculo(null, "EXC2A23", "41345678901", null, true);
        var registro = frota.adicionarObservacao(veiculo.id(), LocalDate.of(2037, 3, 5), "Troca de pneus");
        var registroOutro = frota.adicionarObservacao(outro.id(), LocalDate.of(2037, 3, 5), "Outro veículo");

        assertThrows(EntidadeNaoEncontradoException.class,
                () -> frota.excluirObservacao(veiculo.id(), registroOutro.id()));
        assertThrows(EntidadeNaoEncontradoException.class,
                () -> frota.excluirObservacao(veiculo.id(), UUID.randomUUID()));
        frota.arquivarVeiculo(veiculo.id(), true);
        assertThrows(RegraDeNegocioException.class, () -> frota.excluirObservacao(veiculo.id(), registro.id()));
        frota.arquivarVeiculo(veiculo.id(), false);
        mvc.perform(delete("/frota/veiculos/{id}/observacoes/{observacaoId}", veiculo.id(), registro.id()))
                .andExpect(status().isOk());
        assertEquals(0, frota.listarObservacoes(veiculo.id(), 0, 5, "", null, null).totalElementos());
        assertEquals(1, frota.listarObservacoes(outro.id(), 0, 5, "", null, null).totalElementos());
    }

    @Test
    @Transactional
    void exclusaoDeVinculoConsideraMotoristaVeiculoEPeriodoInclusivo() {
        var categoria = motoristas.salvarCategoria(null, "Exclusão vínculo");
        var motorista = motoristas.salvar(null, "Motorista vínculo", "11987654329", categoria.id());
        var veiculo = frota.salvarVeiculo(null, "VWX1Y23", "72345678901", null, true);
        var inicio = LocalDate.of(2037, 2, 1);
        var fim = inicio.plusDays(2);
        frota.vincularMotorista(veiculo.id(), motorista.id(), inicio);
        frota.encerrarVinculo(veiculo.id(), motorista.id(), inicio, fim);
        criarViagem(fim.plusDays(1), motorista.id(), veiculo.id(), "00000000000000000000000000000090");

        frota.excluirVinculo(veiculo.id(), motorista.id(), inicio);
        frota.vincularMotorista(veiculo.id(), motorista.id(), inicio);
        frota.encerrarVinculo(veiculo.id(), motorista.id(), inicio, fim);
        criarViagem(fim, motorista.id(), veiculo.id(), "00000000000000000000000000000089");
        assertThrows(RegraDeNegocioException.class,
                () -> frota.excluirVinculo(veiculo.id(), motorista.id(), inicio));
    }

    @Test
    @Transactional
    void historicoNaoSugereVeiculoDeViagemPosteriorNoMesmoDia() {
        var categoria = motoristas.salvarCategoria(null, "Histórico viagem");
        var motorista = motoristas.salvar(null, "Motorista viagem", "11987654325", categoria.id());
        jdbc.update("INSERT IGNORE INTO tipo_veiculos (id,nome,capacidade) VALUES "
                + "(UNHEX('00000000000000000000000000000099'), 'Tipo frota teste', 4)");
        var tipo = UUID.fromString("00000000-0000-0000-0000-000000000099");
        var anterior = frota.salvarVeiculo(null, "JKL1M23", "52345678901", null, true, tipo);
        var posterior = frota.salvarVeiculo(null, "NOP1Q23", "62345678901", null, true, tipo);
        var data = LocalDate.of(2038, 1, 1);
        criarViagem(data, motorista.id(), anterior.id(), "00000000000000000000000000000096");
        criarViagem(data, motorista.id(), posterior.id(), "00000000000000000000000000000097");
        criarViagem(data, motorista.id(), null, "00000000000000000000000000000098");
        jdbc.update("UPDATE veiculos_agendamento SET hora_saida = '08:00:00' WHERE id = UNHEX('00000000000000000000000000000096')");
        jdbc.update("UPDATE veiculos_agendamento SET hora_saida = '11:00:00' WHERE id = UNHEX('00000000000000000000000000000097')");
        jdbc.update("UPDATE veiculos_agendamento SET hora_saida = '09:00:00' WHERE id = UNHEX('00000000000000000000000000000098')");

        var atual = UUID.fromString("00000000-0000-0000-0000-000000000098");
        assertEquals(anterior.id(), viagensFrota.opcoes(atual, data, java.util.List.of(motorista.id()))
                .sugestoes().get(motorista.id()));
    }

    private void criarViagem(LocalDate data, UUID motoristaId, UUID idVeiculoFrota, String idVeiculo) {
        jdbc.update("INSERT IGNORE INTO dias_agendamento (data, aberto_em) VALUES (?, NOW())", data);
        jdbc.update("INSERT IGNORE INTO tipo_veiculos (id,nome,capacidade) VALUES "
                + "(UNHEX('00000000000000000000000000000099'), 'Tipo frota teste', 4)");
        jdbc.update("INSERT INTO veiculos_agendamento "
                + "(id,data,tipo_veiculo_id,nome_tipo_veiculo,capacidade,hora_saida_calculada,motorista_id,veiculo_frota_id) "
                + "VALUES (UNHEX(?),?,UNHEX('00000000000000000000000000000099'),'Tipo teste',4,0,UNHEX(?),UNHEX(?))",
                idVeiculo, data, motoristaId.toString().replace("-", ""),
                idVeiculoFrota == null ? null : idVeiculoFrota.toString().replace("-", ""));
    }
}
