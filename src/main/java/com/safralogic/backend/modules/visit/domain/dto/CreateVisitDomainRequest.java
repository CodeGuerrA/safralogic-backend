package com.safralogic.backend.modules.visit.domain.dto;

import java.time.LocalDate;

public record CreateVisitDomainRequest(
        Long fieldId,
        String usuarioId,
        String title,
        LocalDate date,
        String diagnostico,
        String atividades,
        String proximasEtapas
) {}
