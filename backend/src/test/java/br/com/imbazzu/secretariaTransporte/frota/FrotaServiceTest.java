package br.com.imbazzu.secretariaTransporte.frota;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.RegraDeNegocioException;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.EntidadeNaoEncontradoException;
import br.com.imbazzu.secretariaTransporte.localidades.adapters.out.entiadeJpa.CidadeJpa;
import br.com.imbazzu.secretariaTransporte.localidades.adapters.out.repositorio.CidadeRepository;
import br.com.imbazzu.secretariaTransporte.motorista.MotoristaJpa;
import br.com.imbazzu.secretariaTransporte.motorista.MotoristaRepository;
import br.com.imbazzu.secretariaTransporte.tipoVeiculo.adpter.out.repositorio.TipoVeiculoQueryRepository;
import br.com.imbazzu.secretariaTransporte.veiculo.adpter.out.repositorio.VeiculoAgendaRepository;
import br.com.imbazzu.secretariaTransporte.agendamento.core.porta.out.AgendamentoQueryPorta;
import br.com.imbazzu.secretariaTransporte.agendamento.core.domain.Agendamento;
import br.com.imbazzu.secretariaTransporte.veiculo.adpter.out.entidadeJpa.VeiculoAgendaJpa;
import br.com.imbazzu.secretariaTransporte.veiculo.core.domain.VeiculoAberto;

class FrotaServiceTest {
    private final VeiculoFrotaRepository veiculos = org.mockito.Mockito.mock(VeiculoFrotaRepository.class);
    private final MotoristaVeiculoRepository vinculos = org.mockito.Mockito.mock(MotoristaVeiculoRepository.class);
    private final MultaRepository multas = org.mockito.Mockito.mock(MultaRepository.class);
    private final MotoristaRepository motoristas = org.mockito.Mockito.mock(MotoristaRepository.class);
    private final CidadeRepository cidades = org.mockito.Mockito.mock(CidadeRepository.class);
    private final TipoVeiculoQueryRepository tiposVeiculo = org.mockito.Mockito.mock(TipoVeiculoQueryRepository.class);
    private final VeiculoAgendaRepository viagens = org.mockito.Mockito.mock(VeiculoAgendaRepository.class);
    private final TipificacaoRepository tipificacoes = org.mockito.Mockito.mock(TipificacaoRepository.class);
    private final AgendamentoQueryPorta agenda = org.mockito.Mockito.mock(AgendamentoQueryPorta.class);
    private final ObservacaoVeiculoRepository observacoes = org.mockito.Mockito.mock(ObservacaoVeiculoRepository.class);
    private final FrotaService service = new FrotaService(
            veiculos, vinculos, multas, motoristas, cidades, tiposVeiculo, viagens,
            tipificacoes, agenda, observacoes);

    @Test
    void relatorioMostraSaidaCalculadaERealSeparadamente() {
        var data = LocalDate.of(2035, 6, 10);
        var motorista = new MotoristaJpa();
        motorista.setId(UUID.randomUUID());
        motorista.setNome("Motorista");
        var multa = new MultaJpa();
        multa.setId(UUID.randomUUID());
        multa.setMotoristaId(motorista.getId());
        multa.setDataInfracao(data);
        var viagem = new VeiculoAgendaJpa();
        viagem.setId(UUID.randomUUID());
        viagem.setData(data);
        viagem.setIdMotorista(motorista.getId());
        viagem.setHorarioChegada(LocalTime.of(12, 0));
        viagem.setSaidaConfirmadaEm(data.atTime(7, 45));
        var tipo = UUID.randomUUID();
        var veiculo = new VeiculoAberto(viagem.getId(), data, tipo, "Carro", 4, null, null, true);
        var passageiro = Agendamento.criar(data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                tipo, UUID.randomUUID(), java.time.Duration.ofHours(1), java.time.Duration.ZERO,
                LocalTime.of(9, 0), false, 0);
        passageiro.atribuirVeiculo(viagem.getId());
        when(multas.findById(multa.getId())).thenReturn(Optional.of(multa));
        when(motoristas.findById(motorista.getId())).thenReturn(Optional.of(motorista));
        when(motoristas.findAllById(List.of(motorista.getId()))).thenReturn(List.of(motorista));
        when(viagens.findByDataOrderById(data)).thenReturn(List.of(viagem));
        when(agenda.listarVeiculos(data)).thenReturn(List.of(veiculo));
        when(agenda.listarAgendamentos(data)).thenReturn(List.of(passageiro));

        var resultado = service.relatorioMulta(multa.getId()).viagens().getFirst();
        assertEquals(LocalTime.of(8, 0), resultado.horarioSaida());
        assertEquals(LocalTime.of(7, 45), resultado.horarioSaidaReal());
        assertEquals(LocalTime.of(12, 0), resultado.horarioChegada());
    }

    @Test
    void encerraVigenciaEReassociacaoNaoReabreHistorico() {
        var motorista = new MotoristaJpa();
        motorista.setId(UUID.randomUUID());
        var antigo = new VeiculoFrotaJpa();
        antigo.setId(UUID.randomUUID());
        var novo = new VeiculoFrotaJpa();
        novo.setId(UUID.randomUUID());
        var vinculo = new MotoristaVeiculoJpa();
        vinculo.setMotorista(motorista);
        vinculo.setVeiculo(antigo);
        vinculo.setInicioVigencia(LocalDate.of(2035, 1, 1));
        var historico = new ArrayList<>(List.of(vinculo));
        when(motoristas.bloquear(motorista.getId())).thenReturn(Optional.of(motorista));
        when(vinculos.buscarHistoricoMotorista(motorista.getId())).thenReturn(historico);
        when(veiculos.findById(novo.getId())).thenReturn(Optional.of(novo));

        assertThrows(RegraDeNegocioException.class, () -> service.encerrarVinculo(
                antigo.getId(), motorista.getId(), vinculo.getInicioVigencia(), LocalDate.of(2034, 12, 31)));
        service.encerrarVinculo(antigo.getId(), motorista.getId(), vinculo.getInicioVigencia(), LocalDate.of(2035, 1, 3));
        service.vincularMotorista(novo.getId(), motorista.getId(), LocalDate.of(2035, 1, 8));

        assertEquals(LocalDate.of(2035, 1, 3), vinculo.getFimVigencia());
        assertEquals(LocalDate.of(2035, 1, 8), historico.get(1).getInicioVigencia());
    }

    @Test
    void impedeExcluirVinculoComViagemNoPeriodoEMantemOsDemaisExcluiveis() {
        var motorista = new MotoristaJpa();
        motorista.setId(UUID.randomUUID());
        var veiculo = new VeiculoFrotaJpa();
        veiculo.setId(UUID.randomUUID());
        var vinculo = new MotoristaVeiculoJpa();
        vinculo.setMotorista(motorista);
        vinculo.setVeiculo(veiculo);
        vinculo.setInicioVigencia(LocalDate.of(2035, 1, 1));
        vinculo.setFimVigencia(LocalDate.of(2035, 1, 3));
        when(motoristas.bloquear(motorista.getId())).thenReturn(Optional.of(motorista));
        when(vinculos.buscarHistoricoMotorista(motorista.getId())).thenReturn(List.of(vinculo));
        when(viagens.existeViagemNoVinculo(motorista.getId(), veiculo.getId(),
                vinculo.getInicioVigencia(), vinculo.getFimVigencia())).thenReturn(true, false);

        assertThrows(RegraDeNegocioException.class,
                () -> service.excluirVinculo(veiculo.getId(), motorista.getId(), vinculo.getInicioVigencia()));
        service.excluirVinculo(veiculo.getId(), motorista.getId(), vinculo.getInicioVigencia());
        verify(vinculos).delete(vinculo);
    }

    @Test
    void naoSubstituiHistoricoDeVinculoIniciadoNoMesmoDia() {
        var motorista = new MotoristaJpa();
        motorista.setId(UUID.randomUUID());
        var antigo = new VeiculoFrotaJpa();
        antigo.setId(UUID.randomUUID());
        var novo = new VeiculoFrotaJpa();
        novo.setId(UUID.randomUUID());
        var vinculo = new MotoristaVeiculoJpa();
        vinculo.setMotorista(motorista);
        vinculo.setVeiculo(antigo);
        vinculo.setInicioVigencia(LocalDate.of(2035, 1, 1));
        when(motoristas.bloquear(motorista.getId())).thenReturn(Optional.of(motorista));
        when(veiculos.findById(novo.getId())).thenReturn(Optional.of(novo));
        when(vinculos.buscarHistoricoMotorista(motorista.getId())).thenReturn(new ArrayList<>(List.of(vinculo)));

        assertThrows(RegraDeNegocioException.class,
                () -> service.vincularMotorista(novo.getId(), motorista.getId(), vinculo.getInicioVigencia()));
        assertEquals(antigo.getId(), vinculo.getVeiculo().getId());
    }

    @Test
    void naoEncurtaVinculoEncerradoNoMesmoDiaDaNovaAssociacao() {
        var motorista = new MotoristaJpa();
        motorista.setId(UUID.randomUUID());
        var antigo = new VeiculoFrotaJpa();
        antigo.setId(UUID.randomUUID());
        var novo = new VeiculoFrotaJpa();
        novo.setId(UUID.randomUUID());
        var vinculo = new MotoristaVeiculoJpa();
        vinculo.setMotorista(motorista);
        vinculo.setVeiculo(antigo);
        vinculo.setInicioVigencia(LocalDate.of(2035, 1, 1));
        vinculo.setFimVigencia(LocalDate.of(2035, 1, 3));
        when(motoristas.bloquear(motorista.getId())).thenReturn(Optional.of(motorista));
        when(veiculos.findById(novo.getId())).thenReturn(Optional.of(novo));
        when(vinculos.buscarHistoricoMotorista(motorista.getId())).thenReturn(new ArrayList<>(List.of(vinculo)));

        assertThrows(RegraDeNegocioException.class,
                () -> service.vincularMotorista(novo.getId(), motorista.getId(), vinculo.getFimVigencia()));
        assertEquals(LocalDate.of(2035, 1, 3), vinculo.getFimVigencia());
    }

    @Test
    void novaMultaSalvaTipificacaoEInformacoesDoAuto() {
        UUID cidadeId = UUID.randomUUID();
        var cidade = new CidadeJpa();
        cidade.setId(cidadeId);
        cidade.setNome("São Paulo");
        cidade.setEstado(br.com.imbazzu.secretariaTransporte.localidades.core.domain.CidadeEstadoEnum.SP);
        var tipificacao = new TipificacaoJpa();
        tipificacao.setCodigo("745-5/0");
        tipificacao.setDescricao("Excesso de velocidade");
        when(cidades.findById(cidadeId)).thenReturn(Optional.of(cidade));
        when(tipificacoes.findById("745-5/0")).thenReturn(Optional.of(tipificacao));
        var capturado = new MultaJpa[1];
        when(multas.save(any(MultaJpa.class))).thenAnswer(invocacao -> {
            capturado[0] = invocacao.getArgument(0);
            assertEquals("AUTO-1", capturado[0].getNumeroAuto());
            assertEquals("745-5/0", capturado[0].getCodigoInfracao());
            return capturado[0];
        });

        var multa = service.cadastrarMulta(null, null, cidadeId, "ABC1234", "12345678901",
                LocalDate.of(2035, 6, 10), LocalTime.of(14, 30), "745-5/0",
                new BigDecimal("125.50"), "AUTO-1", 4, null);

        assertEquals("AUTO-1", multa.numeroAuto());
        assertEquals("745-5/0", multa.codigoInfracao());
        assertEquals("Excesso de velocidade", multa.tipo());
        assertEquals(4, multa.pontos());
        assertEquals("AUTO-1", capturado[0].getNumeroAuto());
    }

    @Test
    void editaMultaSemAlterarStatusOuDescricaoHistorica() {
        var multa = new MultaJpa();
        multa.setId(UUID.randomUUID());
        multa.setCidadeId(UUID.randomUUID());
        multa.setMunicipio("São Paulo - SP");
        multa.setCodigoInfracao("745-5/0");
        multa.setTipo("Descrição original");
        multa.setStatus(StatusMulta.PAGA);
        var tipificacao = new TipificacaoJpa();
        tipificacao.setCodigo("745-5/0");
        tipificacao.setDescricao("Descrição atual");
        when(multas.findById(multa.getId())).thenReturn(Optional.of(multa));
        when(tipificacoes.findById("745-5/0")).thenReturn(Optional.of(tipificacao));
        when(multas.save(any(MultaJpa.class))).thenAnswer(i -> i.getArgument(0));

        var resultado = service.editarMulta(multa.getId(), null, null, multa.getCidadeId(),
                "ABC1234", "12345678901", LocalDate.of(2035, 6, 11), LocalTime.of(8, 30),
                "745-5/0", new BigDecimal("200.00"), "NOVO", 4, null);
        assertEquals(multa.getId(), resultado.id());
        assertEquals(StatusMulta.PAGA, resultado.status());
        assertEquals("Descrição original", resultado.tipo());
        assertEquals("NOVO", resultado.numeroAuto());
        assertEquals(LocalDate.of(2035, 6, 11), resultado.data());
        assertThrows(RegraDeNegocioException.class, () -> service.editarMulta(multa.getId(),
                null, null, null, "ABC1234", "12345678901", LocalDate.now(), LocalTime.NOON,
                "745-5/0", BigDecimal.ONE, "NOVO", 4, null));
    }

    @Test
    void aoTrocarVeiculoFechaVigenciaAnteriorNoDiaAnterior() {
        UUID motoristaId = UUID.randomUUID();
        var motorista = new MotoristaJpa();
        motorista.setId(motoristaId);
        var veiculoAntigo = new VeiculoFrotaJpa();
        veiculoAntigo.setId(UUID.randomUUID());
        veiculoAntigo.setPlaca("ABC1234");
        var veiculoNovo = new VeiculoFrotaJpa();
        veiculoNovo.setId(UUID.randomUUID());
        veiculoNovo.setPlaca("DEF1G23");
        var anterior = new MotoristaVeiculoJpa();
        anterior.setId(UUID.randomUUID());
        anterior.setMotorista(motorista);
        anterior.setVeiculo(veiculoAntigo);
        anterior.setInicioVigencia(LocalDate.of(2035, 1, 1));
        var historico = new ArrayList<>(List.of(anterior));
        when(veiculos.findById(veiculoNovo.getId())).thenReturn(Optional.of(veiculoNovo));
        when(motoristas.bloquear(motoristaId)).thenReturn(Optional.of(motorista));
        when(vinculos.buscarHistoricoMotorista(motoristaId)).thenReturn(historico);

        service.vincularMotorista(veiculoNovo.getId(), motoristaId, LocalDate.of(2035, 1, 5));

        assertEquals(LocalDate.of(2035, 1, 4), anterior.getFimVigencia());
        assertEquals(veiculoNovo.getId(), historico.get(1).getVeiculo().getId());
        assertEquals(LocalDate.of(2035, 1, 5), historico.get(1).getInicioVigencia());
        verify(vinculos).saveAllAndFlush(historico);
    }

    @Test
    void rejeitaPlacaInvalidaAntesDePersistirVeiculo() {
        assertThrows(RegraDeNegocioException.class,
                () -> service.salvarVeiculo(null, "123", "12345678901", null, true));
    }

    @Test
    void cadastraMultaComVeiculoNaoRegistradoEInfratorEscolhidoManualmente() {
        UUID motoristaId = UUID.randomUUID();
        var motorista = new MotoristaJpa();
        motorista.setId(motoristaId);
        motorista.setNome("Motorista escolhido");
        when(motoristas.findById(motoristaId)).thenReturn(Optional.of(motorista));
        when(multas.save(any(MultaJpa.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        var multa = service.cadastrarMulta(null, motoristaId, "abc-1234", "12345678901",
                LocalDate.of(2035, 6, 10), LocalTime.of(14, 30), "São Paulo",
                "Excesso de velocidade", new BigDecimal("125.50"));

        assertEquals("ABC1234", multa.placa());
        assertEquals(motoristaId, multa.motoristaId());
        assertEquals("Motorista escolhido", multa.motoristaNome());
        assertEquals(new BigDecimal("125.50"), multa.valor());
    }

    @Test
    void cadastraMultaUsandoCidadeCadastradaEIniciaComoPendente() {
        UUID cidadeId = UUID.randomUUID();
        var cidade = new CidadeJpa();
        cidade.setId(cidadeId);
        cidade.setNome("São Paulo");
        cidade.setEstado(br.com.imbazzu.secretariaTransporte.localidades.core.domain.CidadeEstadoEnum.SP);
        when(cidades.findById(cidadeId)).thenReturn(Optional.of(cidade));
        when(multas.save(any(MultaJpa.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        var multa = service.cadastrarMulta(null, null, cidadeId, "abc-1234", "12345678901",
                LocalDate.of(2035, 6, 10), LocalTime.of(14, 30),
                "Excesso de velocidade", new BigDecimal("125.50"));

        assertEquals(cidadeId, multa.cidadeId());
        assertEquals("São Paulo - SP", multa.municipio());
        assertEquals(StatusMulta.PENDENTE, multa.status());
    }

    @Test
    void excluiVeiculoSomenteSemHistoricoOuMultas() {
        UUID veiculoId = UUID.randomUUID();
        var veiculo = new VeiculoFrotaJpa();
        veiculo.setId(veiculoId);
        when(veiculos.findById(veiculoId)).thenReturn(Optional.of(veiculo));
        when(vinculos.existsByVeiculo_Id(veiculoId)).thenReturn(true);

        assertThrows(RegraDeNegocioException.class, () -> service.excluirVeiculo(veiculoId));
    }

    @Test
    void arquivaVeiculoPreservandoORegistro() {
        UUID veiculoId = UUID.randomUUID();
        var veiculo = new VeiculoFrotaJpa();
        veiculo.setId(veiculoId);
        when(veiculos.findById(veiculoId)).thenReturn(Optional.of(veiculo));

        service.arquivarVeiculo(veiculoId, true);

        org.junit.jupiter.api.Assertions.assertNotNull(veiculo.getDataArquivado());
    }

    @Test
    void registraObservacaoDeManutencaoComDataETextoNormalizado() {
        var id = UUID.randomUUID();
        var veiculo = new VeiculoFrotaJpa();
        veiculo.setId(id);
        when(veiculos.findById(id)).thenReturn(Optional.of(veiculo));
        when(observacoes.save(any(ObservacaoVeiculoJpa.class))).thenAnswer(i -> i.getArgument(0));
        var data = LocalDate.of(2035, 6, 10);

        var observacao = service.adicionarObservacao(id, data, " Troca de óleo realizada ");

        assertEquals(data, observacao.data());
        assertEquals("Troca de óleo realizada", observacao.observacao());
        verify(observacoes).save(any(ObservacaoVeiculoJpa.class));
    }

    @Test
    void rejeitaObservacaoEmVeiculoArquivadoOuSemTexto() {
        var id = UUID.randomUUID();
        var veiculo = new VeiculoFrotaJpa();
        veiculo.setId(id);
        veiculo.setDataArquivado(java.time.LocalDateTime.now());
        when(veiculos.findById(id)).thenReturn(Optional.of(veiculo));

        assertThrows(RegraDeNegocioException.class,
                () -> service.adicionarObservacao(id, LocalDate.now(), "Pneus trocados"));
        veiculo.setDataArquivado(null);
        assertThrows(RegraDeNegocioException.class,
                () -> service.adicionarObservacao(id, LocalDate.now(), " "));
    }

    @Test
    void exclusaoDeObservacaoExigeVeiculoAtivoERegistroPertencente() {
        var id = UUID.randomUUID();
        var registroId = UUID.randomUUID();
        var veiculo = new VeiculoFrotaJpa();
        veiculo.setId(id);
        when(veiculos.findById(id)).thenReturn(Optional.of(veiculo));
        assertThrows(EntidadeNaoEncontradoException.class, () -> service.excluirObservacao(id, registroId));
        var registro = new ObservacaoVeiculoJpa();
        when(observacoes.findByIdAndVeiculoId(registroId, id)).thenReturn(Optional.of(registro));
        veiculo.setDataArquivado(java.time.LocalDateTime.now());
        assertThrows(RegraDeNegocioException.class, () -> service.excluirObservacao(id, registroId));
        veiculo.setDataArquivado(null);
        service.excluirObservacao(id, registroId);
        verify(observacoes).delete(registro);
    }

    @Test
    void sugereMotoristasTambemParaVeiculoTerceirizadoCadastrado() {
        UUID veiculoId = UUID.randomUUID();
        UUID motoristaId = UUID.randomUUID();
        var veiculo = new VeiculoFrotaJpa();
        veiculo.setId(veiculoId);
        veiculo.setDaFrota(false);
        when(veiculos.findById(veiculoId)).thenReturn(Optional.of(veiculo));
        when(vinculos.buscarMotoristasQueViajaram(veiculoId, LocalDate.of(2035, 6, 10)))
                .thenReturn(List.<Object[]>of(new Object[] {motoristaId, "Motorista terceirizado"}));

        var sugestoes = service.sugerirMotoristas(veiculoId, LocalDate.of(2035, 6, 10));

        assertEquals(1, sugestoes.size());
        assertEquals(motoristaId, sugestoes.getFirst().id());
        assertEquals("Motorista terceirizado", sugestoes.getFirst().nome());
    }
}
