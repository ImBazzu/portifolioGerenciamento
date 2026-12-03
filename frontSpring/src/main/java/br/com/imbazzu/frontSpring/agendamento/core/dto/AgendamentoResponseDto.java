package br.com.imbazzu.frontSpring.agendamento.core.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public record AgendamentoResponseDto(
        UUID id,
        LocalDate data,
        UUID idPessoa,
        UUID idLista,
        UUID idRegraCadastro,
        UUID idTipoVeiculo,
        UUID idDestino,
        LocalTime horarioChegada,
        LocalTime horarioSaidaNecessario,
        boolean buscarNaResidencia,
        int acompanhantes,
        UUID idVeiculoAberto,
        List<UUID> idsVeiculosCompativeis,
        String autorNome,
        String observacao) {
    public AgendamentoResponseDto(UUID id, LocalDate data, UUID idPessoa, UUID idLista, UUID idRegraCadastro,
            UUID idTipoVeiculo, UUID idDestino, LocalTime horarioChegada, LocalTime horarioSaidaNecessario,
            boolean buscarNaResidencia, int acompanhantes, UUID idVeiculoAberto,
            List<UUID> idsVeiculosCompativeis, String autorNome) {
        this(id, data, idPessoa, idLista, idRegraCadastro, idTipoVeiculo, idDestino, horarioChegada,
                horarioSaidaNecessario, buscarNaResidencia, acompanhantes, idVeiculoAberto,
                idsVeiculosCompativeis, autorNome, null);
    }

    public AgendamentoResponseDto(UUID id, LocalDate data, UUID idPessoa, UUID idLista, UUID idRegraCadastro,
            UUID idTipoVeiculo, UUID idDestino, LocalTime horarioChegada, LocalTime horarioSaidaNecessario,
            boolean buscarNaResidencia, int acompanhantes, UUID idVeiculoAberto, List<UUID> idsVeiculosCompativeis) {
        this(id, data, idPessoa, idLista, idRegraCadastro, idTipoVeiculo, idDestino, horarioChegada,
                horarioSaidaNecessario, buscarNaResidencia, acompanhantes, idVeiculoAberto,
                idsVeiculosCompativeis, null, null);
    }
}