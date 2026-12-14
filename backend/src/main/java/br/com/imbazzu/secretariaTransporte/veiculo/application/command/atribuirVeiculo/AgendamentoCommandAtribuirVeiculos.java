package br.com.imbazzu.secretariaTransporte.veiculo.application.command.atribuirVeiculo;

import java.util.List;
import java.util.UUID;

public record AgendamentoCommandAtribuirVeiculos(List<UUID> idsAgendamentos, UUID idVeiculo) {
}
