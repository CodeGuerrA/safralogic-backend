package com.safralogic.backend.modules.visit.domain.dto;

import java.util.List;

public record UpdateVisitDomainRequest(
        Long id,
        String title,
        String diagnostico,
        String atividades,
        String proximasEtapas,
        List<DiagnosticItemDomainRequest> diagnosticItems,
        List<String> fotos
) {}
