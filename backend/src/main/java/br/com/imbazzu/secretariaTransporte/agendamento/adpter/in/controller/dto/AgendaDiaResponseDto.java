package br.com.imbazzu.secretariaTransporte.agendamento.adpter.in.controller.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record AgendaDiaResponseDto(
        LocalDate data,
        List<VeiculoAbertoResponseDto> veiculos,
        List<AgendamentoResponseDto> passageirosPendentes,
        List<AgendamentoCanceladoResponseDto> passageirosCancelados,
        List<UUID> ordemCadastro) {

    public AgendaDiaResponseDto(
            LocalDate data,
            List<VeiculoAbertoResponseDto> veiculos,
            List<AgendamentoResponseDto> passageirosPendentes) {
        this(data, veiculos, passageirosPendentes, List.of(), List.of());
    }
}
