package br.com.imbazzu.secretariaTransporte.frota;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.imbazzu.secretariaTransporte.auditoria.application.AuditoriaService;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.RegraDeNegocioException;
import br.com.imbazzu.secretariaTransporte.motorista.MotoristaRepository;
import br.com.imbazzu.secretariaTransporte.veiculo.adpter.out.entidadeJpa.VeiculoAgendaJpa;
import br.com.imbazzu.secretariaTransporte.veiculo.adpter.out.repositorio.VeiculoAgendaRepository;

class ViagemFrotaServiceTest {
    private final VeiculoAgendaRepository viagens = mock(VeiculoAgendaRepository.class);
    private final VeiculoFrotaRepository veiculos = mock(VeiculoFrotaRepository.class);
    private final MotoristaVeiculoRepository vinculos = mock(MotoristaVeiculoRepository.class);
    private final MotoristaRepository motoristas = mock(MotoristaRepository.class);
    private final ViagemFrotaService service = new ViagemFrotaService(
            viagens, veiculos, vinculos, motoristas, mock(AuditoriaService.class));

    @Test
    void sugereVinculoVigenteAntesDoHistorico() {
        var viagem = new VeiculoAgendaJpa();
        viagem.setId(UUID.randomUUID());
        viagem.setData(LocalDate.of(2035, 1, 10));
        viagem.setIdTipoVeiculo(UUID.randomUUID());
        var veiculo = new VeiculoFrotaJpa();
        veiculo.setId(UUID.randomUUID());
        veiculo.setTipoVeiculoId(viagem.getIdTipoVeiculo());
        var motoristaId = UUID.randomUUID();
        var vinculo = new MotoristaVeiculoJpa();
        vinculo.setVeiculo(veiculo);
        vinculo.setInicioVigencia(viagem.getData().minusDays(1));
        vinculo.setFimVigencia(viagem.getData());
        when(viagens.findById(viagem.getId())).thenReturn(Optional.of(viagem));
        when(veiculos.findAllByDataArquivadoIsNullOrderByPlacaAsc()).thenReturn(List.of(veiculo));
        when(vinculos.buscarHistoricoMotorista(motoristaId)).thenReturn(List.of(vinculo));

        assertEquals(veiculo.getId(), service.opcoes(viagem.getId(), viagem.getData(), List.of(motoristaId))
                .sugestoes().get(motoristaId));
    }

    @Test
    void mantemVeiculoArquivadoDaViagemSemSugeriLo() {
        var viagem = new VeiculoAgendaJpa();
        viagem.setId(UUID.randomUUID());
        viagem.setData(LocalDate.of(2035, 1, 10));
        viagem.setIdTipoVeiculo(UUID.randomUUID());
        var veiculo = new VeiculoFrotaJpa();
        veiculo.setId(UUID.randomUUID());
        veiculo.setTipoVeiculoId(viagem.getIdTipoVeiculo());
        veiculo.setDataArquivado(LocalDateTime.now());
        viagem.setIdVeiculoFrota(veiculo.getId());
        when(viagens.findById(viagem.getId())).thenReturn(Optional.of(viagem));
        when(veiculos.findById(veiculo.getId())).thenReturn(Optional.of(veiculo));

        var opcoes = service.opcoes(viagem.getId(), viagem.getData(), List.of());
        assertEquals(veiculo.getId(), opcoes.atual());
        assertEquals(veiculo.getId(), opcoes.veiculos().getFirst().id());
        assertEquals(0, opcoes.sugestoes().size());
    }

    @Test
    void sugereUltimaViagemQuandoNaoHaVinculoVigente() {
        var viagem = new VeiculoAgendaJpa();
        viagem.setId(UUID.randomUUID());
        viagem.setData(LocalDate.of(2035, 1, 10));
        viagem.setHorarioSaida(LocalTime.of(9, 0));
        viagem.setIdTipoVeiculo(UUID.randomUUID());
        var veiculo = new VeiculoFrotaJpa();
        veiculo.setId(UUID.randomUUID());
        veiculo.setTipoVeiculoId(viagem.getIdTipoVeiculo());
        var anterior = new VeiculoAgendaJpa();
        anterior.setIdVeiculoFrota(veiculo.getId());
        var motoristaId = UUID.randomUUID();
        when(viagens.findById(viagem.getId())).thenReturn(Optional.of(viagem));
        when(veiculos.findAllByDataArquivadoIsNullOrderByPlacaAsc()).thenReturn(List.of(veiculo));
        when(viagens.historicoVeiculos(motoristaId, viagem.getIdTipoVeiculo(), viagem.getData(),
                viagem.getHorarioSaida(), viagem.getId())).thenReturn(List.of(anterior));

        assertEquals(veiculo.getId(), service.opcoes(viagem.getId(), viagem.getData(), List.of(motoristaId))
                .sugestoes().get(motoristaId));
    }

    @Test
    void rejeitaVeiculoDeOutroTipo() {
        var viagem = new VeiculoAgendaJpa();
        viagem.setId(UUID.randomUUID());
        viagem.setIdTipoVeiculo(UUID.randomUUID());
        var veiculo = new VeiculoFrotaJpa();
        veiculo.setId(UUID.randomUUID());
        veiculo.setTipoVeiculoId(UUID.randomUUID());
        when(viagens.findById(viagem.getId())).thenReturn(Optional.of(viagem));
        when(veiculos.findById(veiculo.getId())).thenReturn(Optional.of(veiculo));

        assertThrows(RegraDeNegocioException.class,
                () -> service.atribuir(viagem.getId(), null, veiculo.getId(), LocalTime.NOON, UUID.randomUUID()));
    }

    @Test
    void chegadaESelecaoSaoAtualizadasSemSobrescreverUmaAOutra() {
        var viagem = new VeiculoAgendaJpa();
        viagem.setId(UUID.randomUUID());
        viagem.setData(LocalDate.of(2035, 1, 10));
        viagem.setIdMotorista(UUID.randomUUID());
        viagem.setIdVeiculoFrota(UUID.randomUUID());
        when(viagens.findById(viagem.getId())).thenReturn(Optional.of(viagem));
        var motoristaAnterior = viagem.getIdMotorista();
        var veiculoAnterior = viagem.getIdVeiculoFrota();
        service.atualizarChegada(viagem.getId(), viagem.getData(), LocalTime.of(17, 30), UUID.randomUUID());
        assertEquals(motoristaAnterior, viagem.getIdMotorista());
        assertEquals(veiculoAnterior, viagem.getIdVeiculoFrota());
        service.atribuirSemAlterarChegada(viagem.getId(), null, null, UUID.randomUUID());
        assertEquals(LocalTime.of(17, 30), viagem.getHorarioChegada());
        assertThrows(br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.EntidadeNaoEncontradoException.class,
                () -> service.atualizarChegada(viagem.getId(), viagem.getData().plusDays(1), null, UUID.randomUUID()));
        assertEquals(LocalTime.of(17, 30), viagem.getHorarioChegada());
        service.atualizarChegada(viagem.getId(), viagem.getData(), null, UUID.randomUUID());
        org.junit.jupiter.api.Assertions.assertNull(viagem.getHorarioChegada());
    }
}
