package br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class MontadorObservacaoAgendamentoTest {

    @Test
    void incluiSolicitanteMotivoEObservacaoNaObservacaoDoAgendamento() {
        assertEquals(
                "Solicitante: Hospital\nMotivo: Atendimento urgente\nObservação: Levar cadeira",
                MontadorObservacaoAgendamento.montar(
                        " Levar cadeira ", " Hospital ", " Atendimento urgente "));
    }

    @Test
    void devolveNuloQuandoTodosOsCamposEstaoVazios() {
        assertNull(MontadorObservacaoAgendamento.montar(" ", null, ""));
    }
}
