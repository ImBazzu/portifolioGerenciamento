package br.com.imbazzu.frontSpring.relatorio.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class AnalisePeriodoTest {
    private static final UUID LISTA = UUID.randomUUID();
    private static final UUID CIDADE = UUID.randomUUID();
    private static final UUID DESTINO = UUID.randomUUID();

    private PassageiroPeriodo registro(LocalDate data, String lista, String cidade, String destino,
            LocalTime saida, boolean cancelado) {
        return new PassageiroPeriodo(UUID.randomUUID(), "Pessoa", null, null, null, data,
                LISTA, lista, CIDADE, cidade, DESTINO, destino, null, null, null, 0, 0, 0,
                null, saida, false, cancelado, null);
    }

    @Test
    void agrupaListasECidadesComCancelamentosSeparadosPorIdentificador() {
        var inicio = LocalDate.of(2030, 1, 1);
        var registros = List.of(
                registro(inicio, "Saúde", "Cidade", "Hospital", LocalTime.of(7, 30), false),
                registro(inicio, "Saúde", "Cidade", "Hospital", LocalTime.of(7, 30), true),
                registro(inicio, "Nome alterado", "Cidade", "Hospital", LocalTime.of(8, 0), false));
        var listas = AnalisePeriodo.montar("listas", inicio, inicio, registros);
        assertEquals(3, listas.total());
        assertEquals(List.of(new AnalisePeriodo.Contagem("Saúde", 2, 1)), listas.listas());
        var cidades = AnalisePeriodo.montar("cidades-destinos", inicio, inicio, registros);
        assertEquals(List.of(new AnalisePeriodo.Contagem("Cidade", 2, 1)), cidades.cidades());
        assertEquals(List.of(new AnalisePeriodo.Destino("Cidade", "Hospital", 2, 1)), cidades.destinos());
    }

    @Test
    void frequenciasExcluemCanceladosEAgregamDiasComMarcacoes() {
        var inicio = LocalDate.of(2030, 1, 31);
        var registros = List.of(
                registro(inicio, "Lista", "Cidade", "Hospital", LocalTime.of(7, 30), false),
                registro(inicio, "Lista", "Cidade", "Hospital", LocalTime.of(7, 30), true),
                registro(inicio.plusDays(2), "Lista", "Cidade", "Hospital", null, false));
        var dados = AnalisePeriodo.montar("agendamentos", inicio, inicio.plusDays(2), registros);
        assertEquals(3, dados.total());
        assertEquals(List.of(new AnalisePeriodo.Dia(inicio, 1),
                new AnalisePeriodo.Dia(inicio.plusDays(2), 1)), dados.dias());
        assertEquals(List.of(new AnalisePeriodo.Ponto("01/2030", 1),
                new AnalisePeriodo.Ponto("02/2030", 1)), dados.meses());
        assertEquals(List.of(new AnalisePeriodo.Saida("07:30", "Cidade", 1),
                new AnalisePeriodo.Saida("Não informado", "Cidade", 1)), dados.saidas());
    }

    @Test
    void periodoSemRegistrosRetornaDadosVazios() {
        var dia = LocalDate.of(2030, 1, 1);
        var dados = AnalisePeriodo.montar("agendamentos", dia, dia, List.of());
        assertEquals(0, dados.total());
        assertEquals(List.of(), dados.dias());
        assertEquals(List.of(), dados.meses());
        assertEquals(List.of(), dados.saidas());
    }

    @Test
    void camposSemNomeSaoIdentificadosSemMisturarDestinosDeCidadesDistintas() {
        var dia = LocalDate.of(2030, 1, 1);
        var a = new PassageiroPeriodo(UUID.randomUUID(), "Pessoa", null, null, null, dia,
                null, null, null, null, null, null, null, null, null, 0, 0, 0,
                null, null, false, false, null);
        var b = new PassageiroPeriodo(UUID.randomUUID(), "Pessoa", null, null, null, dia,
                null, null, UUID.randomUUID(), "Outra cidade", null, null, null, null,
                null, 0, 0, 0, null, null, false, true, null);
        var listas = AnalisePeriodo.montar("listas", dia, dia, List.of(a, b));
        assertEquals(List.of(new AnalisePeriodo.Contagem("Lista não informada", 1, 1)), listas.listas());
        var destinos = AnalisePeriodo.montar("cidades-destinos", dia, dia, List.of(a, b)).destinos();
        assertEquals(2, destinos.size());
        assertEquals(new AnalisePeriodo.Destino("Cidade não informada", "Destino não informado", 1, 0),
                destinos.get(0));
        assertEquals(new AnalisePeriodo.Destino("Outra cidade", "Destino não informado", 0, 1),
                destinos.get(1));
    }
}
