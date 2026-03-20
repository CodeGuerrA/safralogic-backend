package com.safralogic.backend.modules.visit.domain.dto;

public record UpdateVisitDomainRequest(
        Long id,
        String title,
        String diagnostico,
        String atividades,
        String proximasEtapas
) {}
