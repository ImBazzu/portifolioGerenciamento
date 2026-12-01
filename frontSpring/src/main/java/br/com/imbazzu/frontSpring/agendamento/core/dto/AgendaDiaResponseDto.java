package br.com.imbazzu.frontSpring.agendamento.core.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record AgendaDiaResponseDto(
        LocalDate data,
        List<VeiculoAbertoResponseDto> veiculos,
        List<AgendamentoResponseDto> passageirosPendentes,
        List<AgendamentoCanceladoResponseDto> passageirosCancelados,
        List<UUID> ordemCadastro) {

    public AgendaDiaResponseDto(LocalDate data, List<VeiculoAbertoResponseDto> veiculos,
            List<AgendamentoResponseDto> passageirosPendentes,
            List<AgendamentoCanceladoResponseDto> passageirosCancelados) {
        this(data, veiculos, passageirosPendentes, passageirosCancelados, List.of());
    }

    public AgendaDiaResponseDto(
            LocalDate data,
            List<VeiculoAbertoResponseDto> veiculos,
            List<AgendamentoResponseDto> passageirosPendentes) {
        this(data, veiculos, passageirosPendentes, List.of(), List.of());
    }

    public boolean possuiAgendamento(UUID idPessoa) {
        if (idPessoa == null) {
            return false;
        }
        return passageirosPendentes.stream().anyMatch(p -> idPessoa.equals(p.idPessoa()))
                || veiculos.stream().flatMap(v -> v.passageiros().stream())
                        .anyMatch(p -> idPessoa.equals(p.idPessoa()));
    }
}
