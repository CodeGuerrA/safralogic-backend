package com.safralogic.backend.modules.visit.domain.dto;

import java.util.List;

public record UpdateVisitDomainRequest(
        Long id,
        String title,
        String diagnosis,
        String activities,
        String nextSteps,
        List<DiagnosticItemDomainRequest> diagnosticItems,
        List<String> photos
) {}
