package br.com.imbazzu.secretariaTransporte.agendamento.application.query.buscarDia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import br.com.imbazzu.secretariaTransporte.agendamento.core.model.AgendamentoCanceladoDados;
import br.com.imbazzu.secretariaTransporte.agendamento.core.domain.Agendamento;
import br.com.imbazzu.secretariaTransporte.agendamento.core.porta.out.AgendamentoQueryPorta;
import br.com.imbazzu.secretariaTransporte.veiculo.core.domain.VeiculoAberto;
import br.com.imbazzu.secretariaTransporte.veiculo.core.domain.FinalidadeAberturaVeiculo;

@ExtendWith(MockitoExtension.class)
class AgendamentoQueryBuscarDiaHandlerTest {

    @Mock
    private AgendamentoQueryPorta consultas;

    @InjectMocks
    private AgendamentoQueryBuscarDiaHandler handler;

    @Test
    void retornaAgendaVaziaParaDataSemCadastro() {
        var data = LocalDate.of(2032, 1, 1);
        var agenda = handler.handler(new AgendamentoQueryBuscarDia(data));
        assertEquals(data, agenda.data());
        assertEquals(List.of(), agenda.veiculos());
        assertEquals(List.of(), agenda.passageirosPendentes());
        assertEquals(List.of(), agenda.passageirosCancelados());
    }

    @Test
    void incluiViagensCanceladasNaConsultaDoDia() {
        var data = LocalDate.of(2026, 11, 27);
        var cancelado = new AgendamentoCanceladoDados(
                UUID.randomUUID(), data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), LocalTime.of(9, 0), false, 0, "Operador",
                LocalDateTime.of(2026, 11, 26, 18, 30), "Passageiro cancelou");
        when(consultas.listarAgendamentos(data)).thenReturn(List.of());
        when(consultas.listarVeiculos(data)).thenReturn(List.of());
        when(consultas.listarAgendamentosCancelados(data)).thenReturn(List.of(cancelado));

        var agenda = handler.handler(new AgendamentoQueryBuscarDia(data));

        assertEquals(List.of(cancelado), agenda.passageirosCancelados());
    }

    @Test
    void carroSelecionadoPodeMudarDePosicaoQuandoRecebeHorarioMasMantemPassageiro() {
        var data = LocalDate.of(2026, 12, 1);
        var tipo = UUID.randomUUID();
        var primeiro = new VeiculoAberto(UUID.randomUUID(), data, tipo, "Carro", 4, null, null, true);
        var segundo = new VeiculoAberto(UUID.randomUUID(), data, tipo, "Carro", 4, null, null, true);
        var passageiro = Agendamento.criar(data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                tipo, UUID.randomUUID(), Duration.ZERO, Duration.ZERO, LocalTime.of(9, 0), false, 0);
        passageiro.atribuirVeiculo(segundo.id());
        when(consultas.listarVeiculos(data)).thenReturn(List.of(primeiro, segundo));
        when(consultas.listarAgendamentos(data)).thenReturn(List.of(passageiro));
        when(consultas.listarIdsPorOrdemCadastro(data)).thenReturn(List.of(passageiro.getId()));

        var agenda = handler.handler(new AgendamentoQueryBuscarDia(data));
        assertEquals(List.of(passageiro.getId()), agenda.ordemCadastro());
        var veiculos = agenda.veiculos();
        assertEquals(segundo.id(), veiculos.get(0).id());
        assertEquals(passageiro.getId(), veiculos.get(0).passageiros().get(0).id());
        assertEquals(primeiro.id(), veiculos.get(1).id());
        assertEquals(List.of(), veiculos.get(1).passageiros());
    }

    @Test
    void preservaSugestaoCalculadaQuandoHaSaidaManual() {
        var data = LocalDate.of(2026, 12, 1);
        var tipo = UUID.randomUUID();
        var veiculo = new VeiculoAberto(UUID.randomUUID(), data, tipo, "Carro", 4,
                null, LocalTime.of(6, 0), true);
        var passageiro = Agendamento.criar(data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                tipo, UUID.randomUUID(), Duration.ofHours(1), Duration.ZERO, LocalTime.of(9, 0), false, 0);
        passageiro.atribuirVeiculo(veiculo.id());
        when(consultas.listarVeiculos(data)).thenReturn(List.of(veiculo));
        when(consultas.listarAgendamentos(data)).thenReturn(List.of(passageiro));

        var resultado = handler.handler(new AgendamentoQueryBuscarDia(data)).veiculos().getFirst();
        assertEquals(LocalTime.of(6, 0), resultado.horarioSaida());
        assertEquals(LocalTime.of(6, 0), resultado.horarioSaidaManual());
        assertEquals(LocalTime.of(8, 0), resultado.horarioSaidaSugerido());
    }

    @Test
    void incluiChegadaMesmoSemMotoristaNaAgenda() {
        var data = LocalDate.of(2026, 12, 1);
        var veiculo = new VeiculoAberto(UUID.randomUUID(), data, UUID.randomUUID(), "Carro", 4,
                null, LocalTime.of(6, 0), true, null, FinalidadeAberturaVeiculo.AJUSTE, null,
                LocalTime.of(12, 15));
        when(consultas.listarVeiculos(data)).thenReturn(List.of(veiculo));
        when(consultas.listarAgendamentos(data)).thenReturn(List.of());

        assertEquals(LocalTime.of(12, 15),
                handler.handler(new AgendamentoQueryBuscarDia(data)).veiculos().getFirst().horarioChegada());
    }
}
