package br.com.imbazzu.frontSpring.agendamento.core.dto;

import java.time.LocalTime;
import java.util.UUID;

public record AgendamentoRequestDto(
        UUID idPessoa,
        UUID idLista,
        UUID idTipoVeiculo,
        UUID idDestino,
        LocalTime horarioChegada,
        boolean buscarNaResidencia,
        int acompanhantes,
        UUID idVeiculo,
        boolean informarHorarioSaida,
        boolean confirmarMesmoDia,
        String observacao,
        boolean abrirCarroEspecial) {

    public AgendamentoRequestDto(UUID idPessoa, UUID idLista, UUID idTipoVeiculo, UUID idDestino,
            LocalTime horarioChegada, boolean buscarNaResidencia, int acompanhantes, UUID idVeiculo,
            boolean informarHorarioSaida, boolean confirmarMesmoDia, String observacao) {
        this(idPessoa, idLista, idTipoVeiculo, idDestino, horarioChegada, buscarNaResidencia, acompanhantes,
                idVeiculo, informarHorarioSaida, confirmarMesmoDia, observacao, false);
    }

    public AgendamentoRequestDto(
            UUID idPessoa, UUID idLista, UUID idTipoVeiculo, UUID idDestino,
            LocalTime horarioChegada, boolean buscarNaResidencia, int acompanhantes, UUID idVeiculo,
            boolean informarHorarioSaida) {
        this(idPessoa, idLista, idTipoVeiculo, idDestino, horarioChegada,
                buscarNaResidencia, acompanhantes, idVeiculo, informarHorarioSaida, false, null);
    }

    public AgendamentoRequestDto(UUID idPessoa, UUID idLista, UUID idTipoVeiculo, UUID idDestino,
            LocalTime horarioChegada, boolean buscarNaResidencia, int acompanhantes, UUID idVeiculo,
            boolean informarHorarioSaida, boolean confirmarMesmoDia) {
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
