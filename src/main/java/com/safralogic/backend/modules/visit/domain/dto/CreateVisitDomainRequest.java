package com.safralogic.backend.modules.visit.domain.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * @param clientRequestId identificador de envio gerado pelo cliente (opcional): torna a criação
 *                        idempotente por usuário, para o reenvio de uma fila offline não duplicar.
 *                        Quando presente, o item de diagnóstico não encontrado vira erro (F7).
 * @param cycleId         safra em que a visita foi feita (opcional); sem ela vale a safra ativa do talhão.
 * @param startedAt       instante de início no relógio do aparelho (opcional); sem ele vale a hora do envio.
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
        UUID clientRequestId,
        Long cycleId,
        Instant startedAt) {

    /** Criação com identificador de envio, sem safra nem hora do campo. */
    public CreateVisitDomainRequest(Long fieldId, String usuarioId, String title, LocalDate date,
            String diagnostico, String atividades, String proximasEtapas,
            List<DiagnosticItemDomainRequest> diagnosticItems, UUID clientRequestId) {
        this(fieldId, usuarioId, title, date, diagnostico, atividades, proximasEtapas, diagnosticItems,
                clientRequestId, null, null);
    }

    /** Criação sem identificador de envio (cliente web). */
    public CreateVisitDomainRequest(Long fieldId, String usuarioId, String title, LocalDate date,
            String diagnostico, String atividades, String proximasEtapas,
            List<DiagnosticItemDomainRequest> diagnosticItems) {
        this(fieldId, usuarioId, title, date, diagnostico, atividades, proximasEtapas, diagnosticItems, null, null,
                null);
    }
}
