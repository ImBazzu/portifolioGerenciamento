package br.com.imbazzu.secretariaTransporte.auditoria.application;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.UUID;

public record AuditoriaEventoResponse(
        UUID id,
        String entidadeTipo,
        UUID entidadeId,
        String acao,
        String camposAlterados,
        LocalDateTime ocorridoEm,
        String usuarioNome,
        String pessoaCpf,
        LocalDate dataReferencia,
        String tipoVeiculoNome,
        String motoristaNome) {
}
