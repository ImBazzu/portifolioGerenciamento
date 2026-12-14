package br.com.imbazzu.secretariaTransporte.veiculo.application.command.atribuirVeiculo;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.DadosInvalidosException;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.OperacaoNaoPermitidaException;
import br.com.imbazzu.secretariaTransporte.veiculo.core.domain.FinalidadeAberturaVeiculo;
import br.com.imbazzu.secretariaTransporte.veiculo.core.domain.VeiculoAberto;

class AgendamentoCommandAtribuirVeiculoHandlerTest {
    @Test
    void atribuiVariosPassageirosAvaliandoOcupacaoAcumulada() {
        var consultas = mock(AgendamentoQueryPorta.class);
        var comandos = mock(AgendamentoCommandPorta.class);
        var data = LocalDate.of(2026, 12, 1);
        var tipo = UUID.randomUUID();
        var veiculo = new VeiculoAberto(UUID.randomUUID(), data, tipo, "Carro", 4, null, null, true);
        var primeiro = Agendamento.criar(data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                tipo, UUID.randomUUID(), Duration.ZERO, Duration.ZERO, LocalTime.NOON, false, 1);
        var segundo = Agendamento.criar(data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                tipo, UUID.randomUUID(), Duration.ZERO, Duration.ZERO, LocalTime.NOON, false, 1);
        when(consultas.buscarVeiculo(veiculo.id())).thenReturn(Optional.of(veiculo));
        when(consultas.listarAgendamentos(data)).thenReturn(List.of());
        when(consultas.buscarAgendamento(primeiro.getId())).thenReturn(Optional.of(primeiro));
        when(consultas.buscarAgendamento(segundo.getId())).thenReturn(Optional.of(segundo));

        new AgendamentoCommandAtribuirVeiculoHandler(comandos, consultas)
                .handler(new AgendamentoCommandAtribuirVeiculos(List.of(primeiro.getId(), segundo.getId()), veiculo.id()));

        assertEquals(veiculo.id(), primeiro.getIdVeiculoAberto());
        assertEquals(veiculo.id(), segundo.getIdVeiculoAberto());
        verify(comandos).salvar(primeiro);
        verify(comandos).salvar(segundo);
    }

    @Test
    void rejeitaLoteSemAtribuirParcialmenteQuandoNaoHaAssentos() {
        var consultas = mock(AgendamentoQueryPorta.class);
        var comandos = mock(AgendamentoCommandPorta.class);
        var data = LocalDate.of(2026, 12, 1);
        var tipo = UUID.randomUUID();
        var veiculo = new VeiculoAberto(UUID.randomUUID(), data, tipo, "Carro", 3, null, null, true);
        var primeiro = Agendamento.criar(data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                tipo, UUID.randomUUID(), Duration.ZERO, Duration.ZERO, LocalTime.NOON, false, 1);
        var segundo = Agendamento.criar(data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                tipo, UUID.randomUUID(), Duration.ZERO, Duration.ZERO, LocalTime.NOON, false, 1);
        when(consultas.buscarVeiculo(veiculo.id())).thenReturn(Optional.of(veiculo));
        when(consultas.listarAgendamentos(data)).thenReturn(List.of());
        when(consultas.buscarAgendamento(primeiro.getId())).thenReturn(Optional.of(primeiro));
        when(consultas.buscarAgendamento(segundo.getId())).thenReturn(Optional.of(segundo));
        var handler = new AgendamentoCommandAtribuirVeiculoHandler(comandos, consultas);

        assertThrows(OperacaoNaoPermitidaException.class, () -> handler.handler(
                new AgendamentoCommandAtribuirVeiculos(List.of(primeiro.getId(), segundo.getId()), veiculo.id())));

        assertNull(primeiro.getIdVeiculoAberto());
        assertNull(segundo.getIdVeiculoAberto());
        verify(comandos, never()).salvar(any(Agendamento.class));
    }

    @Test
    void rejeitaIdsDuplicadosOuLoteVazio() {
        var consultas = mock(AgendamentoQueryPorta.class);
        var comandos = mock(AgendamentoCommandPorta.class);
        var handler = new AgendamentoCommandAtribuirVeiculoHandler(comandos, consultas);
        var veiculo = UUID.randomUUID();
        var agendamento = UUID.randomUUID();

        assertThrows(DadosInvalidosException.class, () -> handler.handler(
                new AgendamentoCommandAtribuirVeiculos(List.of(), veiculo)));
        assertThrows(DadosInvalidosException.class, () -> handler.handler(
                new AgendamentoCommandAtribuirVeiculos(List.of(agendamento, agendamento), veiculo)));
        verifyNoInteractions(consultas, comandos);
    }

    @Test
    void atribuicaoManualUsaVeiculoSelecionadoMesmoComDoisCarrosVazios() {
        var consultas = mock(AgendamentoQueryPorta.class);
        var comandos = mock(AgendamentoCommandPorta.class);
        var data = LocalDate.of(2026, 12, 1);
        var tipo = UUID.randomUUID();
        var primeiro = new VeiculoAberto(UUID.randomUUID(), data, tipo, "Carro", 4, null, null, true);
        var segundo = new VeiculoAberto(UUID.randomUUID(), data, tipo, "Carro", 4, null, null, true);
        var handler = new AgendamentoCommandAtribuirVeiculoHandler(comandos, consultas);
        for (var escolhido : List.of(primeiro, segundo)) {
            var passageiro = Agendamento.criar(data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                    tipo, UUID.randomUUID(), Duration.ZERO, Duration.ZERO, LocalTime.NOON, false, 0);
            when(consultas.buscarAgendamento(passageiro.getId())).thenReturn(Optional.of(passageiro));
            when(consultas.buscarVeiculo(escolhido.id())).thenReturn(Optional.of(escolhido));
            when(consultas.listarAgendamentos(data)).thenReturn(List.of(passageiro));
            handler.handler(new AgendamentoCommandAtribuirVeiculo(passageiro.getId(), escolhido.id()));
            assertEquals(escolhido.id(), passageiro.getIdVeiculoAberto());
        }
    }

    @Test
    void insercaoManualRespeitaCapacidadeRealIncluindoAcompanhantes() {
        var consultas = mock(AgendamentoQueryPorta.class);
        var comandos = mock(AgendamentoCommandPorta.class);
        var data = LocalDate.of(2026, 12, 1);
        var tipo = UUID.randomUUID();
        var passageiro = Agendamento.criar(data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                tipo, UUID.randomUUID(), Duration.ZERO, Duration.ZERO, LocalTime.NOON, false, 1);
        var ocupante = Agendamento.criar(data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                tipo, UUID.randomUUID(), Duration.ZERO, Duration.ZERO, LocalTime.NOON, false, 3);
        var id = UUID.randomUUID();
        ocupante.atribuirVeiculo(id);
        when(consultas.buscarAgendamento(passageiro.getId())).thenReturn(Optional.of(passageiro));
        when(consultas.listarAgendamentos(data)).thenReturn(List.of(ocupante, passageiro));
        var handler = new AgendamentoCommandAtribuirVeiculoHandler(comandos, consultas);
        when(consultas.buscarVeiculo(id)).thenReturn(Optional.of(
                new VeiculoAberto(id, data, tipo, "Carro", 4, null, null, true)));
        assertThrows(OperacaoNaoPermitidaException.class,
                () -> handler.handler(new AgendamentoCommandAtribuirVeiculo(passageiro.getId(), id)));
        when(consultas.buscarVeiculo(id)).thenReturn(Optional.of(
                new VeiculoAberto(id, data, tipo, "Carro", 6, null, null, true)));
        handler.handler(new AgendamentoCommandAtribuirVeiculo(passageiro.getId(), id));
        assertEquals(id, passageiro.getIdVeiculoAberto());

        var extra = Agendamento.criar(data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                tipo, UUID.randomUUID(), Duration.ZERO, Duration.ZERO, LocalTime.NOON, false, 0);
        when(consultas.buscarAgendamento(extra.getId())).thenReturn(Optional.of(extra));
        when(consultas.listarAgendamentos(data)).thenReturn(List.of(ocupante, passageiro, extra));
        assertThrows(OperacaoNaoPermitidaException.class,
                () -> handler.handler(new AgendamentoCommandAtribuirVeiculo(extra.getId(), id)));
    }

    @Test
    void veiculoEspecialAceitaPassageiroDeOutraLista() {
        var consultas = mock(AgendamentoQueryPorta.class);
        var comandos = mock(AgendamentoCommandPorta.class);
        var data = LocalDate.of(2026, 12, 1);
        var tipo = UUID.randomUUID();
        var passageiro = Agendamento.criar(data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                tipo, UUID.randomUUID(), Duration.ofHours(1), Duration.ZERO, LocalTime.of(10, 0), false, 0);
        var veiculo = new VeiculoAberto(UUID.randomUUID(), data, tipo, "Carro", 4, null,
                LocalTime.of(8, 0), false, null, FinalidadeAberturaVeiculo.ALTA, UUID.randomUUID());
        when(consultas.buscarAgendamento(passageiro.getId())).thenReturn(Optional.of(passageiro));
        when(consultas.buscarVeiculo(veiculo.id())).thenReturn(Optional.of(veiculo));

        when(consultas.listarAgendamentos(data)).thenReturn(List.of(passageiro));
        new AgendamentoCommandAtribuirVeiculoHandler(comandos, consultas)
                .handler(new AgendamentoCommandAtribuirVeiculo(passageiro.getId(), veiculo.id()));
        assertEquals(veiculo.id(), passageiro.getIdVeiculoAberto());
        verify(comandos).salvar(passageiro);
    }

    @Test
    void veiculoEspecialAceitaSaidaDepoisDaNecessaria() {
        var consultas = mock(AgendamentoQueryPorta.class);
        var comandos = mock(AgendamentoCommandPorta.class);
        var data = LocalDate.of(2026, 12, 1);
        var tipo = UUID.randomUUID();
        var lista = UUID.randomUUID();
        var passageiro = Agendamento.criar(data, UUID.randomUUID(), lista, UUID.randomUUID(),
                tipo, UUID.randomUUID(), Duration.ofHours(1), Duration.ZERO, LocalTime.of(10, 0), false, 0);
        var veiculo = new VeiculoAberto(UUID.randomUUID(), data, tipo, "Carro", 4, null,
                LocalTime.of(9, 30), false, null, FinalidadeAberturaVeiculo.EMERGENCIA, lista);
        when(consultas.buscarAgendamento(passageiro.getId())).thenReturn(Optional.of(passageiro));
        when(consultas.buscarVeiculo(veiculo.id())).thenReturn(Optional.of(veiculo));
        when(consultas.listarAgendamentos(data)).thenReturn(List.of(passageiro));
        var handler = new AgendamentoCommandAtribuirVeiculoHandler(comandos, consultas);

        handler.handler(new AgendamentoCommandAtribuirVeiculo(passageiro.getId(), veiculo.id()));
        assertEquals(veiculo.id(), passageiro.getIdVeiculoAberto());
        verify(comandos).salvar(passageiro);
    }
}
