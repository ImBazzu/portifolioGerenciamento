package br.com.imbazzu.secretariaTransporte.veiculo.application.command.atualizarVeiculo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.imbazzu.secretariaTransporte.agendamento.core.domain.Agendamento;
import br.com.imbazzu.secretariaTransporte.agendamento.core.porta.out.AgendamentoCommandPorta;
import br.com.imbazzu.secretariaTransporte.agendamento.core.porta.out.AgendamentoQueryPorta;
import br.com.imbazzu.secretariaTransporte.veiculo.core.domain.VeiculoAberto;

class AgendamentoCommandAtualizarVeiculoHandlerTest {
    @Test
    void permiteAlterarSaidaMesmoSePassageiroNaoChegariaNoHorario() {
        var comandos = mock(AgendamentoCommandPorta.class);
        var consultas = mock(AgendamentoQueryPorta.class);
        var data = LocalDate.of(2026, 12, 1);
        var tipo = UUID.randomUUID();
        var veiculo = new VeiculoAberto(UUID.randomUUID(), data, tipo, "Ônibus", 40,
                "BUS", LocalTime.of(8, 0), false);
        var passageiro = Agendamento.criar(data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                tipo, UUID.randomUUID(), Duration.ofHours(2), Duration.ZERO, LocalTime.of(10, 0), false, 0);
        passageiro.atribuirVeiculo(veiculo.id());
        when(consultas.buscarVeiculo(veiculo.id())).thenReturn(Optional.of(veiculo));
        when(consultas.diaAberto(data)).thenReturn(true);
        when(consultas.listarAgendamentos(data)).thenReturn(List.of(passageiro));
        when(comandos.salvar(any(VeiculoAberto.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        var atualizado = new AgendamentoCommandAtualizarVeiculoHandler(comandos, consultas)
                .handler(new AgendamentoCommandAtualizarVeiculo(veiculo.id(), "BUS", LocalTime.of(9, 0)));
        assertEquals(LocalTime.of(9, 0), atualizado.horarioSaida());
        verify(comandos).salvar(atualizado);
    }
}
