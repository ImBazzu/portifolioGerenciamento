package br.com.imbazzu.secretariaTransporte.veiculo.application.command.atualizar;

import java.time.LocalTime;
import java.util.UUID;

public record AgendamentoCommandAtualizar(
        UUID id,
        UUID idTipoVeiculo,
        UUID idDestino,
        LocalTime horarioChegada,
        boolean buscarNaResidencia,
        int acompanhantes,
        UUID idVeiculo,
        String observacao) {

    public AgendamentoCommandAtualizar(UUID id, UUID idTipoVeiculo, UUID idDestino,
            LocalTime horarioChegada, boolean buscarNaResidencia, int acompanhantes, UUID idVeiculo) {
        this(id, idTipoVeiculo, idDestino, horarioChegada, buscarNaResidencia, acompanhantes, idVeiculo, null);
    }
}
