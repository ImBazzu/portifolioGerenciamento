package br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio;

import java.util.ArrayList;
import java.util.List;

public final class MontadorObservacaoAgendamento {

    private MontadorObservacaoAgendamento() {
    }

    public static String montar(String observacao, String solicitante, String motivo) {
        List<String> linhas = new ArrayList<>();
        adicionar(linhas, "Solicitante", solicitante);
        adicionar(linhas, "Motivo", motivo);
        adicionar(linhas, "Observação", observacao);
        return linhas.isEmpty() ? null : String.join("\n", linhas);
    }

    private static void adicionar(List<String> linhas, String rotulo, String valor) {
        if (valor != null && !valor.isBlank()) {
            linhas.add(rotulo + ": " + valor.strip());
        }
    }
}
