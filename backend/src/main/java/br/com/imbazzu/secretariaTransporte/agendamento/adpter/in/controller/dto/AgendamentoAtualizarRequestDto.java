package br.com.imbazzu.secretariaTransporte.agendamento.adpter.in.controller.dto;

import java.time.LocalTime;
import java.util.UUID;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AgendamentoAtualizarRequestDto(
        @NotNull UUID idTipoVeiculo,
        @NotNull UUID idDestino,
        @NotNull LocalTime horarioChegada,
        boolean buscarNaResidencia,
        @Min(0) int acompanhantes,
        UUID idVeiculo,
        String observacao) {

    public AgendamentoAtualizarRequestDto(UUID idTipoVeiculo, UUID idDestino, LocalTime horarioChegada,
            boolean buscarNaResidencia, int acompanhantes, UUID idVeiculo) {
        this(idTipoVeiculo, idDestino, horarioChegada, buscarNaResidencia, acompanhantes, idVeiculo, null);
    }
}
