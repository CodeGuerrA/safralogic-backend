package com.safralogic.backend.modules.visit.domain.dto;

import java.time.LocalDate;
import java.util.List;

public record CreateVisitDomainRequest(
                Long fieldId,
                String usuarioId,
                String title,
                LocalDate date,
                String diagnostico,
                String atividades,
                String proximasEtapas,
                List<DiagnosticItemDomainRequest> diagnosticItems) {
}
