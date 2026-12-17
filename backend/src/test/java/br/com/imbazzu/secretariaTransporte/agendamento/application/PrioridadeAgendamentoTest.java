package br.com.imbazzu.secretariaTransporte.agendamento.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import br.com.imbazzu.secretariaTransporte.agendamento.application.command.criar.AgendamentoCommandCriar;
import br.com.imbazzu.secretariaTransporte.agendamento.application.command.criar.AgendamentoCommandCriarHandler;
import br.com.imbazzu.secretariaTransporte.agendamento.application.query.verificarVeiculos.AgendamentoQueryVerificarVeiculos;
import br.com.imbazzu.secretariaTransporte.agendamento.application.query.verificarVeiculos.AgendamentoQueryVerificarVeiculosHandler;
import br.com.imbazzu.secretariaTransporte.agendamento.core.domain.Agendamento;
import br.com.imbazzu.secretariaTransporte.agendamento.core.model.DestinoAgendaDados;
import br.com.imbazzu.secretariaTransporte.agendamento.core.model.PessoaAgendaDados;
import br.com.imbazzu.secretariaTransporte.agendamento.core.model.RegraCadastroAgendaDados;
import br.com.imbazzu.secretariaTransporte.agendamento.core.model.TipoVeiculoAgendaDados;
import br.com.imbazzu.secretariaTransporte.agendamento.core.porta.out.AgendamentoCommandPorta;
import br.com.imbazzu.secretariaTransporte.agendamento.core.porta.out.AgendamentoQueryPorta;
import br.com.imbazzu.secretariaTransporte.agendamento.core.service.CompatibilidadeVeiculoAgendamento;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.DadosInvalidosException;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.EntidadeDuplicadaException;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.OperacaoNaoPermitidaException;
import br.com.imbazzu.secretariaTransporte.veiculo.core.domain.FinalidadeAberturaVeiculo;
import br.com.imbazzu.secretariaTransporte.veiculo.core.domain.VeiculoAberto;

class PrioridadeAgendamentoTest {
    private final AgendamentoQueryPorta consultas = mock(AgendamentoQueryPorta.class);
    private final AgendamentoCommandPorta comandos = mock(AgendamentoCommandPorta.class);
    private final LocalDate data = LocalDate.of(2026, 12, 1);
    private final LocalTime horario = LocalTime.of(10, 0);
    private final UUID pessoa = UUID.randomUUID();
    private final UUID lista = UUID.randomUUID();
    private final UUID tipo = UUID.randomUUID();
    private final UUID destino = UUID.randomUUID();
    private final UUID prioridade = UUID.randomUUID();
    private final UUID autor = UUID.randomUUID();

    @Test
    void exigeConfirmacaoParaNovoAgendamentoNoMesmoDia() {
        preparar(4, prioridade);
        when(consultas.existeAgendamento(data, pessoa)).thenReturn(true);
        var handler = new AgendamentoCommandCriarHandler(comandos, consultas);

        assertThrows(EntidadeDuplicadaException.class, () -> handler.handler(
                new AgendamentoCommandCriar(data, pessoa, lista, null, tipo, destino, horario, true, 0, autor)));
        verify(comandos, never()).salvar(any(Agendamento.class));

        handler.handler(new AgendamentoCommandCriar(
                data, pessoa, lista, null, tipo, destino, horario, true, 0, null, autor, false, true));
        verify(comandos).salvar(any(Agendamento.class));
    }

    @Test
    void confirmacaoNaoIgnoraOutrasValidacoes() {
        preparar(4, prioridade);
        when(consultas.existeAgendamento(data, pessoa)).thenReturn(true);
        assertThrows(DadosInvalidosException.class, () -> new AgendamentoCommandCriarHandler(comandos, consultas)
                .handler(new AgendamentoCommandCriar(
                        data, pessoa, lista, null, tipo, destino, horario, true, 3, null, autor, false, true)));
        verify(comandos, never()).salvar(any(Agendamento.class));
    }

    @Test
    void permiteMenosAcompanhantesQueOMaximoERejeitaQuantidadeAcima() {
        preparar(3, prioridade);
        assertThrows(DadosInvalidosException.class, () -> new AgendamentoCommandCriarHandler(comandos, consultas)
                .handler(new AgendamentoCommandCriar(data, pessoa, lista, null, tipo, destino, horario, true, 3, autor)));
        new AgendamentoCommandCriarHandler(comandos, consultas).handler(
                new AgendamentoCommandCriar(data, pessoa, lista, null, tipo, destino, horario, true, 1, autor));
        var captor = ArgumentCaptor.forClass(Agendamento.class);
        verify(comandos).salvar(captor.capture());
        assertTrue(captor.getValue().isBuscarNaResidencia());
        assertEquals(1, captor.getValue().getAcompanhantes());
    }

    @Test
    void verificacaoPermiteQuantidadeAbaixoDoMaximoERejeitaAcima() {
        preparar(2, prioridade);
        var verificacao = new AgendamentoQueryVerificarVeiculosHandler(consultas).handler(
                new AgendamentoQueryVerificarVeiculos(data, pessoa, lista, destino, horario, 1));
        assertEquals(1, verificacao.veiculosPermitidos().size());
        assertThrows(DadosInvalidosException.class, () -> new AgendamentoQueryVerificarVeiculosHandler(consultas)
                .handler(new AgendamentoQueryVerificarVeiculos(data, pessoa, lista, destino, horario, 3)));
        assertThrows(DadosInvalidosException.class, () -> new AgendamentoCommandCriarHandler(comandos, consultas)
                .handler(new AgendamentoCommandCriar(data, pessoa, lista, null, tipo, destino, horario, true, 3, autor)));
        verify(comandos, never()).salvar(any(Agendamento.class));
    }

    @Test
    void carroPermiteGrupoDeSeisMasRejeitaSete() {
        preparar(4, prioridade);
        when(consultas.buscarPessoa(pessoa)).thenReturn(new PessoaAgendaDados(prioridade, true, true, true, 6));
        var verificar = new AgendamentoQueryVerificarVeiculosHandler(consultas);
        assertEquals(6, verificar.handler(new AgendamentoQueryVerificarVeiculos(
                data, pessoa, lista, destino, horario, 5)).veiculosPermitidos().getFirst().capacidade());
        assertTrue(verificar.handler(new AgendamentoQueryVerificarVeiculos(
                data, pessoa, lista, destino, horario, 6)).veiculosPermitidos().isEmpty());
        var criar = new AgendamentoCommandCriarHandler(comandos, consultas);
        criar.handler(new AgendamentoCommandCriar(data, pessoa, lista, null, tipo, destino, horario, true, 5, autor));
        assertThrows(DadosInvalidosException.class, () -> criar.handler(
                new AgendamentoCommandCriar(data, pessoa, lista, null, tipo, destino, horario, true, 6, autor)));
    }

    @Test
    void regraDeOutraPrioridadeNaoAprovaVeiculo() {
        preparar(4, UUID.randomUUID());
        var verificacao = new AgendamentoQueryVerificarVeiculosHandler(consultas).handler(
                new AgendamentoQueryVerificarVeiculos(data, pessoa, lista, destino, horario, 2));
        assertTrue(verificacao.veiculosPermitidos().isEmpty());
    }

    @Test
    void prioridadeArquivadaImpedeVerificacaoECriacao() {
        preparar(4, prioridade);
        when(consultas.buscarPessoa(pessoa)).thenReturn(new PessoaAgendaDados(prioridade, true, false, true, 2));
        assertThrows(OperacaoNaoPermitidaException.class, () -> new AgendamentoQueryVerificarVeiculosHandler(consultas)
                .handler(new AgendamentoQueryVerificarVeiculos(data, pessoa, lista, destino, horario, 2)));
        assertThrows(OperacaoNaoPermitidaException.class, () -> new AgendamentoCommandCriarHandler(comandos, consultas)
                .handler(new AgendamentoCommandCriar(data, pessoa, lista, null, tipo, destino, horario, true, 2, autor)));
        verify(comandos, never()).salvar(any(Agendamento.class));
    }

    @Test
    void converteHorarioDeSaidaEmChegadaUsandoTempoDeViagem() {
        preparar(4, prioridade);
        when(consultas.buscarDestino(destino))
                .thenReturn(new DestinoAgendaDados(UUID.randomUUID(), Duration.ofMinutes(45), true));

        new AgendamentoCommandCriarHandler(comandos, consultas).handler(
                new AgendamentoCommandCriar(
                        data, pessoa, lista, null, tipo, destino, LocalTime.of(9, 0),
                        true, 0, null, autor, true));

        var captor = ArgumentCaptor.forClass(Agendamento.class);
        verify(comandos).salvar(captor.capture());
        assertEquals(LocalTime.of(9, 45), captor.getValue().getHorarioChegada());
    }

    @Test
    void criaAgendamentoJaAtribuidoAoCarroEspecial() {
        preparar(4, prioridade);
        when(consultas.buscarDestino(destino))
                .thenReturn(new DestinoAgendaDados(UUID.randomUUID(), Duration.ofMinutes(45), true));
        var veiculo = new VeiculoAberto(UUID.randomUUID(), data, tipo, "Carro", 4, null,
                LocalTime.of(9, 0), false, null, FinalidadeAberturaVeiculo.EMERGENCIA, lista);
        when(consultas.listarVeiculos(data)).thenReturn(List.of(veiculo));

        new AgendamentoCommandCriarHandler(comandos, consultas).handler(new AgendamentoCommandCriar(
                data, pessoa, lista, null, tipo, destino, LocalTime.of(9, 0), true, 1, veiculo.id(), autor,
                true, false, "Solicitante: Hospital"));

        var captor = ArgumentCaptor.forClass(Agendamento.class);
        verify(comandos).salvar(captor.capture());
        assertEquals(veiculo.id(), captor.getValue().getIdVeiculoAberto());
        assertEquals(LocalTime.of(9, 45), captor.getValue().getHorarioChegada());
        assertEquals("Solicitante: Hospital", captor.getValue().getObservacao());
    }

    @Test
    void criaCarroEspecialComHorarioInformadoNoAgendamento() {
        preparar(4, prioridade);
        when(consultas.finalidadeEspecialLista(lista)).thenReturn(Optional.of("EMERGENCIA"));
        when(consultas.buscarDestino(destino))
                .thenReturn(new DestinoAgendaDados(UUID.randomUUID(), Duration.ofMinutes(45), true));
        when(comandos.salvar(any(VeiculoAberto.class))).thenAnswer(invocacao -> invocacao.getArgument(0));
        new AgendamentoCommandCriarHandler(comandos, consultas).handler(new AgendamentoCommandCriar(
                data, pessoa, lista, null, tipo, destino, LocalTime.of(9, 0), true, 1, null, autor,
                true, false, "Emergência", true));

        var carro = ArgumentCaptor.forClass(VeiculoAberto.class);
        var passageiro = ArgumentCaptor.forClass(Agendamento.class);
        verify(comandos).salvar(carro.capture());
        verify(comandos).salvar(passageiro.capture());
        assertEquals(6, carro.getValue().capacidade());
        assertEquals(LocalTime.of(9, 0), carro.getValue().horarioSaida());
        assertEquals(FinalidadeAberturaVeiculo.EMERGENCIA, carro.getValue().finalidadeAbertura());
        assertEquals(carro.getValue().id(), passageiro.getValue().getIdVeiculoAberto());
        assertEquals(LocalTime.of(9, 45), passageiro.getValue().getHorarioChegada());
    }

    @Test
    void naoAbreCarroEspecialParaListaComumOuSemHorarioDeSaida() {
        preparar(4, prioridade);
        var handler = new AgendamentoCommandCriarHandler(comandos, consultas);
        assertThrows(DadosInvalidosException.class, () -> handler.handler(new AgendamentoCommandCriar(
                data, pessoa, lista, null, tipo, destino, horario, true, 0, null, autor,
                true, false, null, true)));
        assertThrows(DadosInvalidosException.class, () -> handler.handler(new AgendamentoCommandCriar(
                data, pessoa, lista, null, tipo, destino, horario, true, 0, null, autor,
                false, false, null, true)));
        verify(comandos, never()).salvar(any(VeiculoAberto.class));
        verify(comandos, never()).salvar(any(Agendamento.class));
    }

    @Test
    void criacaoNoCarroEspecialRespeitaCapacidadeHorarioELista() {
        preparar(4, prioridade);
        var id = UUID.randomUUID();
        var veiculo = new VeiculoAberto(id, data, tipo, "Carro", 4, null,
                LocalTime.of(9, 0), false, null, FinalidadeAberturaVeiculo.ALTA, lista);
        when(consultas.listarVeiculos(data)).thenReturn(List.of(veiculo));
        var ocupante = Agendamento.criar(data, UUID.randomUUID(), lista, UUID.randomUUID(), tipo,
                destino, Duration.ZERO, Duration.ZERO, LocalTime.of(10, 0), false, 2);
        ocupante.atribuirVeiculo(id);
        when(consultas.listarAgendamentos(data)).thenReturn(List.of(ocupante));
        var handler = new AgendamentoCommandCriarHandler(comandos, consultas);
        assertThrows(OperacaoNaoPermitidaException.class, () -> handler.handler(new AgendamentoCommandCriar(
                data, pessoa, lista, null, tipo, destino, horario, true, 1, id, autor)));

        when(consultas.listarAgendamentos(data)).thenReturn(List.of());
        assertThrows(OperacaoNaoPermitidaException.class, () -> handler.handler(new AgendamentoCommandCriar(
                data, pessoa, lista, null, tipo, destino, LocalTime.of(8, 0), true, 0, id, autor)));

        var outraLista = new VeiculoAberto(id, data, tipo, "Carro", 4, null, LocalTime.of(9, 0), false,
                null, FinalidadeAberturaVeiculo.ALTA, UUID.randomUUID());
        when(consultas.listarVeiculos(data)).thenReturn(List.of(outraLista));
        assertThrows(OperacaoNaoPermitidaException.class, () -> handler.handler(new AgendamentoCommandCriar(
                data, pessoa, lista, null, tipo, destino, horario, true, 0, id, autor)));
        verify(comandos, never()).salvar(any(Agendamento.class));
    }

    @Test
    void carroEspecialConsideraTempoDeViagemAoValidarSaidaFixa() {
        preparar(4, prioridade);
        when(consultas.buscarDestino(destino))
                .thenReturn(new DestinoAgendaDados(UUID.randomUUID(), Duration.ofMinutes(45), true));
        var veiculo = new VeiculoAberto(UUID.randomUUID(), data, tipo, "Carro", 4, null,
                LocalTime.of(9, 0), false, null, FinalidadeAberturaVeiculo.ALTA, lista);
        when(consultas.listarVeiculos(data)).thenReturn(List.of(veiculo));
        var handler = new AgendamentoCommandCriarHandler(comandos, consultas);

        assertThrows(OperacaoNaoPermitidaException.class, () -> handler.handler(new AgendamentoCommandCriar(
                data, pessoa, lista, null, tipo, destino, LocalTime.of(9, 30), true, 0, veiculo.id(), autor)));
        handler.handler(new AgendamentoCommandCriar(
                data, pessoa, lista, null, tipo, destino, LocalTime.of(9, 45), true, 0, veiculo.id(), autor));
        handler.handler(new AgendamentoCommandCriar(
                data, pessoa, lista, null, tipo, destino, LocalTime.of(10, 0), true, 0, veiculo.id(), autor));
        verify(comandos, org.mockito.Mockito.times(2)).salvar(any(Agendamento.class));
    }

    @Test
    void sugestoesNaoIncluemCarroEspecialComSaidaTardia() {
        var veiculo = new VeiculoAberto(UUID.randomUUID(), data, tipo, "Carro", 4, null,
                LocalTime.of(9, 0), false, null, FinalidadeAberturaVeiculo.ALTA, lista);
        var cedo = Agendamento.criar(data, UUID.randomUUID(), lista, UUID.randomUUID(), tipo,
                destino, Duration.ofMinutes(30), Duration.ZERO, LocalTime.of(9, 0), false, 0);
        var noHorario = Agendamento.criar(data, UUID.randomUUID(), lista, UUID.randomUUID(), tipo,
                destino, Duration.ofMinutes(30), Duration.ZERO, LocalTime.of(9, 30), false, 0);

        var resultado = CompatibilidadeVeiculoAgendamento.listarCompativeis(
                List.of(cedo, noHorario), List.of(veiculo),
                Map.of(cedo.getId(), Map.of(tipo, Duration.ZERO),
                        noHorario.getId(), Map.of(tipo, Duration.ZERO)));
        assertEquals(List.of(), resultado.get(cedo.getId()));
        assertEquals(List.of(veiculo.id()), resultado.get(noHorario.getId()));
    }

    @Test
    void verificacaoRespeitaDiasDaSemanaDaRegra() {
        var quinta = LocalDate.of(2026, 11, 19);
        var sabado = LocalDate.of(2026, 11, 21);
        preparar(4, prioridade);
        when(consultas.listarVeiculos(quinta)).thenReturn(List.of());
        when(consultas.listarVeiculos(sabado)).thenReturn(List.of());
        when(consultas.listarRegrasCadastro(lista)).thenReturn(List.of(
                new RegraCadastroAgendaDados(UUID.randomUUID(), List.of(prioridade), List.of(tipo),
                        List.of(), false, null, null, List.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY))));

        var verificacaoQuinta = new AgendamentoQueryVerificarVeiculosHandler(consultas).handler(
                new AgendamentoQueryVerificarVeiculos(quinta, pessoa, lista, destino, horario, 2));
        var verificacaoSabado = new AgendamentoQueryVerificarVeiculosHandler(consultas).handler(
                new AgendamentoQueryVerificarVeiculos(sabado, pessoa, lista, destino, horario, 2));

        assertTrue(verificacaoQuinta.veiculosPermitidos().isEmpty());
        assertTrue(verificacaoQuinta.motivosReprovacao().stream()
                .anyMatch(motivo -> motivo.contains("dia da semana")));
        assertEquals(1, verificacaoSabado.veiculosPermitidos().size());
    }

    private void preparar(int capacidade, UUID prioridadeRegra) {
        when(consultas.listarVeiculos(data)).thenReturn(List.of());
        when(consultas.buscarPessoa(pessoa)).thenReturn(new PessoaAgendaDados(prioridade, true, true, true, 2));
        when(consultas.buscarDestino(destino)).thenReturn(new DestinoAgendaDados(UUID.randomUUID(), Duration.ZERO, true));
        when(consultas.listaAtiva(lista)).thenReturn(true);
        when(consultas.buscarTipoVeiculo(tipo)).thenReturn(new TipoVeiculoAgendaDados(tipo, "Carro", capacidade, true));
        when(consultas.buscarToleranciaSeparacao(lista, tipo)).thenReturn(Optional.of(Duration.ZERO));
        when(consultas.listarRegrasCadastro(lista)).thenReturn(List.of(
                new RegraCadastroAgendaDados(UUID.randomUUID(), List.of(prioridadeRegra), List.of(tipo),
                        List.of(), false, null, null, List.of())));
    }
}
