package br.com.imbazzu.secretariaTransporte.frota;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.imbazzu.secretariaTransporte.auditoria.application.AuditoriaService;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.EntidadeNaoEncontradoException;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.RegraDeNegocioException;
import br.com.imbazzu.secretariaTransporte.motorista.MotoristaRepository;
import br.com.imbazzu.secretariaTransporte.veiculo.adpter.out.repositorio.VeiculoAgendaRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ViagemFrotaService {
    public record Opcao(UUID id, String placa, String identificacao) {}
    public record Opcoes(UUID atual, UUID tipoVeiculoId, List<Opcao> veiculos, java.util.Map<UUID, UUID> sugestoes) {}

    private final VeiculoAgendaRepository viagens;
    private final VeiculoFrotaRepository veiculos;
    private final MotoristaVeiculoRepository vinculos;
    private final MotoristaRepository motoristas;
    private final AuditoriaService auditoria;

    @Transactional(readOnly = true)
    public Opcoes opcoes(UUID viagemId, LocalDate data, List<UUID> motoristaIds) {
        var viagem = viagens.findById(viagemId).filter(v -> data.equals(v.getData()))
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Viagem não encontrada nesta data."));
        var disponiveis = new java.util.ArrayList<>(veiculos.findAllByDataArquivadoIsNullOrderByPlacaAsc().stream()
                .filter(v -> viagem.getIdTipoVeiculo().equals(v.getTipoVeiculoId())).toList());
        if (viagem.getIdVeiculoFrota() != null && disponiveis.stream()
                .noneMatch(v -> viagem.getIdVeiculoFrota().equals(v.getId()))) {
            disponiveis.add(veiculos.findById(viagem.getIdVeiculoFrota())
                    .orElseThrow(() -> new EntidadeNaoEncontradoException("Veículo da viagem não encontrado.")));
        }
        var ids = disponiveis.stream().filter(v -> v.getDataArquivado() == null)
                .map(VeiculoFrotaJpa::getId).collect(java.util.stream.Collectors.toSet());
        var sugestoes = new java.util.HashMap<UUID, UUID>();
        for (var motorista : motoristaIds) {
            var vinculo = vinculos.buscarHistoricoMotorista(motorista).stream()
                    .filter(v -> !v.getInicioVigencia().isAfter(data)
                            && (v.getFimVigencia() == null || !v.getFimVigencia().isBefore(data))
                            && ids.contains(v.getVeiculo().getId()))
                    .findFirst();
            UUID sugerido = vinculo.map(v -> v.getVeiculo().getId()).orElse(null);
            if (sugerido == null) {
                sugerido = viagens.historicoVeiculos(motorista, viagem.getIdTipoVeiculo(), data,
                        viagem.getHorarioSaida(), viagemId).stream()
                        .map(v -> v.getIdVeiculoFrota()).filter(ids::contains).findFirst().orElse(null);
            }
            if (sugerido != null) sugestoes.put(motorista, sugerido);
        }
        return new Opcoes(viagem.getIdVeiculoFrota(), viagem.getIdTipoVeiculo(), disponiveis.stream()
                .map(v -> new Opcao(v.getId(), v.getPlaca(), v.getIdentificacao())).toList(), sugestoes);
    }

    @Transactional
    public void atribuir(UUID viagemId, UUID motoristaId, UUID veiculoId, LocalTime chegada, UUID autor) {
        atribuir(viagemId, motoristaId, veiculoId, chegada, autor, true);
    }

    @Transactional
    public void atribuirSemAlterarChegada(UUID viagemId, UUID motoristaId, UUID veiculoId, UUID autor) {
        atribuir(viagemId, motoristaId, veiculoId, null, autor, false);
    }

    private void atribuir(UUID viagemId, UUID motoristaId, UUID veiculoId, LocalTime chegada, UUID autor, boolean alterarChegada) {
        var viagem = viagens.findById(viagemId)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Viagem não encontrada."));
        if (motoristaId != null) {
            var motorista = motoristas.bloquear(motoristaId)
                    .orElseThrow(() -> new EntidadeNaoEncontradoException("Motorista não encontrado."));
            if (motorista.getDataArquivado() != null && !motoristaId.equals(viagem.getIdMotorista()))
                throw new RegraDeNegocioException("O motorista está arquivado.");
        }
        if (veiculoId != null) {
            var veiculo = veiculos.findById(veiculoId)
                    .orElseThrow(() -> new EntidadeNaoEncontradoException("Veículo não encontrado."));
            if (!Objects.equals(veiculo.getTipoVeiculoId(), viagem.getIdTipoVeiculo()))
                throw new RegraDeNegocioException("O tipo do veículo não corresponde ao tipo da viagem.");
            if (veiculo.getDataArquivado() != null && !veiculoId.equals(viagem.getIdVeiculoFrota()))
                throw new RegraDeNegocioException("O veículo está arquivado.");
        }
        viagem.setIdMotorista(motoristaId);
        viagem.setIdVeiculoFrota(veiculoId);
        if (alterarChegada) viagem.setHorarioChegada(chegada);
        auditoria.registrar(autor, "VIAGEM", viagemId, "Motorista e veículo da viagem atualizados",
                alterarChegada ? "motorista, veículo, horário de chegada" : "motorista, veículo", motoristaId);
    }

    @Transactional
    public void atualizarChegada(UUID viagemId, LocalDate data, LocalTime chegada, UUID autor) {
        var viagem = viagens.findById(viagemId).filter(v -> data.equals(v.getData()))
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Viagem não encontrada nesta data."));
        viagem.setHorarioChegada(chegada);
        auditoria.registrar(autor, "VIAGEM", viagemId, "Horário de chegada da viagem atualizado",
                "horarioChegada", viagem.getIdMotorista());
    }
}
