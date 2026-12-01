package br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.view.DestinoView;
import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.view.OpcoesAgendamento;
import br.com.imbazzu.frontSpring.agendamento.core.dto.AgendamentoResponseDto;
import br.com.imbazzu.frontSpring.pessoa.core.dto.PessoaResponseDto;
import br.com.imbazzu.frontSpring.pessoa.core.porta.in.PessoaApplicationPorta;

class MontadorDetalhesPassageirosTest {
    @Test
    void mantemDestinoDeCadaAgendamentoDaMesmaPessoa() {
        var pessoas = mock(PessoaApplicationPorta.class);
        var pessoa = new PessoaResponseDto(UUID.randomUUID(), "Ana", "", UUID.randomUUID(),
                "Padrão", "Alta", UUID.randomUUID(), 0, false, 0, false, null, "", null, "11987654321");
        when(pessoas.buscar(pessoa.id())).thenReturn(pessoa);
        var destinoIda = new DestinoView(UUID.randomUUID(), UUID.randomUUID(), "Cidade A", "Hospital A");
        var destinoAlta = new DestinoView(UUID.randomUUID(), UUID.randomUUID(), "Cidade B", "Hospital B");
        var opcoes = new OpcoesAgendamento(List.of(), List.of(), List.of(), List.of(destinoIda, destinoAlta));
        var ida = agendamento(pessoa.id(), destinoIda.id());
        var alta = agendamento(pessoa.id(), destinoAlta.id());

        var detalhes = new MontadorDetalhesPassageiros(pessoas).montar(List.of(ida), List.of(alta), opcoes);

        assertEquals("Hospital A", detalhes.get(ida.id()).destino());
        assertEquals("Hospital B", detalhes.get(alta.id()).destino());
    }

    private static AgendamentoResponseDto agendamento(UUID pessoa, UUID destino) {
        return new AgendamentoResponseDto(UUID.randomUUID(), LocalDate.of(2026, 12, 1),
                pessoa, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), destino,
                LocalTime.NOON, LocalTime.of(11, 0), false, 0, null, List.of());
    }
}
