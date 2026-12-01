package br.com.imbazzu.secretariaTransporte.auditoria.application;

import java.util.List;

public record AuditoriaPaginaResponse(
        List<AuditoriaEventoResponse> content,
        int number,
        int totalPages,
        long totalElements) {
}
