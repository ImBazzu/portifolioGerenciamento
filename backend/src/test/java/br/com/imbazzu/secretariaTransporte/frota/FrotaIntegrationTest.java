package br.com.imbazzu.secretariaTransporte.frota;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import br.com.imbazzu.secretariaTransporte.motorista.MotoristaService;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.RegraDeNegocioException;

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
