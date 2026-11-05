package com.safralogic.backend.modules.visit.domain.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * @param clientRequestId identificador de envio gerado pelo cliente (opcional): torna a criação
 *                        idempotente por usuário, para o reenvio de uma fila offline não duplicar.
 */
public record CreateVisitDomainRequest(
        Long fieldId,
        String usuarioId,
        String title,
        LocalDate date,
        String diagnostico,
        String atividades,
        String proximasEtapas,
        List<DiagnosticItemDomainRequest> diagnosticItems,
        UUID clientRequestId) {

    /** Criação sem identificador de envio (cliente web). */
    public CreateVisitDomainRequest(Long fieldId, String usuarioId, String title, LocalDate date,
            String diagnostico, String atividades, String proximasEtapas,
            List<DiagnosticItemDomainRequest> diagnosticItems) {
        this(fieldId, usuarioId, title, date, diagnostico, atividades, proximasEtapas, diagnosticItems, null);
    }
}
