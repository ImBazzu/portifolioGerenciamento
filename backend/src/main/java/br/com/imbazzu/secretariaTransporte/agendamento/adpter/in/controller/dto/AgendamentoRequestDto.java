package br.com.imbazzu.secretariaTransporte.agendamento.adpter.in.controller.dto;

import java.time.LocalTime;
import java.util.UUID;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AgendamentoRequestDto(
        @NotNull UUID idPessoa,
        @NotNull UUID idLista,
        @NotNull UUID idTipoVeiculo,
        @NotNull UUID idDestino,
        @NotNull LocalTime horarioChegada,
        boolean buscarNaResidencia,
        @Min(0) int acompanhantes,
        UUID idVeiculo,
        Boolean informarHorarioSaida,
        Boolean confirmarMesmoDia,
        String observacao,
        boolean abrirCarroEspecial) {

    public AgendamentoRequestDto {
        informarHorarioSaida = Boolean.TRUE.equals(informarHorarioSaida);
        confirmarMesmoDia = Boolean.TRUE.equals(confirmarMesmoDia);
    }

    public AgendamentoRequestDto(UUID idPessoa, UUID idLista, UUID idTipoVeiculo, UUID idDestino,
            LocalTime horarioChegada, boolean buscarNaResidencia, int acompanhantes, UUID idVeiculo,
            Boolean informarHorarioSaida, Boolean confirmarMesmoDia, String observacao) {
        this(idPessoa, idLista, idTipoVeiculo, idDestino, horarioChegada, buscarNaResidencia, acompanhantes,
                idVeiculo, informarHorarioSaida, confirmarMesmoDia, observacao, false);
    }

    public AgendamentoRequestDto(
            UUID idPessoa, UUID idLista, UUID idTipoVeiculo, UUID idDestino,
            LocalTime horarioChegada, boolean buscarNaResidencia, int acompanhantes, UUID idVeiculo,
            Boolean informarHorarioSaida) {
        this(idPessoa, idLista, idTipoVeiculo, idDestino, horarioChegada,
                buscarNaResidencia, acompanhantes, idVeiculo, informarHorarioSaida, false, null);
    }

    public AgendamentoRequestDto(
            UUID idPessoa, UUID idLista, UUID idTipoVeiculo, UUID idDestino,
            LocalTime horarioChegada, boolean buscarNaResidencia, int acompanhantes, UUID idVeiculo,
            Boolean informarHorarioSaida, boolean confirmarMesmoDia) {
        this(idPessoa, idLista, idTipoVeiculo, idDestino, horarioChegada,
                buscarNaResidencia, acompanhantes, idVeiculo, informarHorarioSaida, confirmarMesmoDia, null);
    }

    public AgendamentoRequestDto(
            UUID idPessoa, UUID idLista, UUID idTipoVeiculo, UUID idDestino,
            LocalTime horarioChegada, boolean buscarNaResidencia, int acompanhantes, UUID idVeiculo) {
        this(idPessoa, idLista, idTipoVeiculo, idDestino, horarioChegada,
                buscarNaResidencia, acompanhantes, idVeiculo, false, false, null);
    }
}
