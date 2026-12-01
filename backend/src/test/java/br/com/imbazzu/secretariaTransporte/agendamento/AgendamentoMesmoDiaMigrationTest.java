package br.com.imbazzu.secretariaTransporte.agendamento;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.DriverManager;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

@Testcontainers(disabledWithoutDocker = true)
class AgendamentoMesmoDiaMigrationTest {
    @Container
    private static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.0");

    @Test
    void preservaAgendamentoEPermiteOutroParaMesmaPessoaEData() throws Exception {
        Flyway.configure().dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
                .locations("classpath:db/migration").target("32").load().migrate();
        try (var conn = DriverManager.getConnection(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
             var sql = conn.createStatement()) {
            sql.executeUpdate("INSERT INTO dias_agendamento (data,aberto_em) VALUES ('2030-01-01',NOW())");
            sql.executeUpdate("INSERT INTO cidades (id,nome,estado,tempo_viagem) VALUES (UNHEX('00000000000000000000000000000011'),'Cidade teste','SP',0)");
            sql.executeUpdate("INSERT INTO destinos (id,nome,cidade_id) VALUES (UNHEX('00000000000000000000000000000012'),'Destino teste',UNHEX('00000000000000000000000000000011'))");
            sql.executeUpdate("INSERT INTO listas (id,nome) VALUES (UNHEX('00000000000000000000000000000013'),'Lista teste')");
            sql.executeUpdate("INSERT INTO tipo_veiculos (id,nome,capacidade) VALUES (UNHEX('00000000000000000000000000000014'),'Tipo teste',4)");
            sql.executeUpdate("INSERT INTO pessoas (id,nome,telefone,especificacao_id) VALUES (UNHEX('00000000000000000000000000000015'),'Pessoa teste','11987654321',UNHEX('00000000000000000000000000000001'))");
            sql.executeUpdate("INSERT INTO agendamentos (id,data,pessoa_id,lista_id,regra_cadastro_id,tipo_veiculo_id,destino_id,"
                    + "tempo_viagem_segundos,tempo_viagem_nanos,tolerancia_segundos,tolerancia_nanos,hora_chegada,buscar_na_residencia,acompanhantes) VALUES "
                    + "(UNHEX('00000000000000000000000000000016'),'2030-01-01',UNHEX('00000000000000000000000000000015'),UNHEX('00000000000000000000000000000013'),UNHEX('00000000000000000000000000000013'),UNHEX('00000000000000000000000000000014'),UNHEX('00000000000000000000000000000012'),0,0,0,0,'10:00',0,1)");
        }
        Flyway.configure().dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
                .locations("classpath:db/migration").load().migrate();
        try (var conn = DriverManager.getConnection(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
             var sql = conn.createStatement()) {
            sql.executeUpdate("INSERT INTO agendamentos (id,data,pessoa_id,lista_id,regra_cadastro_id,tipo_veiculo_id,destino_id,"
                    + "tempo_viagem_segundos,tempo_viagem_nanos,tolerancia_segundos,tolerancia_nanos,hora_chegada,buscar_na_residencia,acompanhantes) VALUES "
                    + "(UNHEX('00000000000000000000000000000017'),'2030-01-01',UNHEX('00000000000000000000000000000015'),UNHEX('00000000000000000000000000000013'),UNHEX('00000000000000000000000000000013'),UNHEX('00000000000000000000000000000014'),UNHEX('00000000000000000000000000000012'),0,0,0,0,'15:00',0,0)");
            try (var rows = sql.executeQuery("SELECT COUNT(*) FROM agendamentos WHERE data='2030-01-01' AND pessoa_id=UNHEX('00000000000000000000000000000015')")) {
                rows.next();
                assertEquals(2, rows.getInt(1));
            }
            try (var rows = sql.executeQuery("SELECT HEX(id) FROM agendamentos WHERE data='2030-01-01' ORDER BY ordem_cadastro")) {
                rows.next();
                assertEquals("00000000000000000000000000000016", rows.getString(1));
                rows.next();
                assertEquals("00000000000000000000000000000017", rows.getString(1));
            }
            sql.executeUpdate("UPDATE agendamentos SET hora_chegada='07:00' WHERE id=UNHEX('00000000000000000000000000000017')");
            try (var rows = sql.executeQuery("SELECT HEX(id) FROM agendamentos WHERE data='2030-01-01' ORDER BY ordem_cadastro")) {
                rows.next();
                assertEquals("00000000000000000000000000000016", rows.getString(1));
                rows.next();
                assertEquals("00000000000000000000000000000017", rows.getString(1));
            }
        }
    }
}
