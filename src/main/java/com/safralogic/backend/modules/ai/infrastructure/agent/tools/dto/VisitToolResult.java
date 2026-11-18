package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import java.time.LocalDate;

import com.safralogic.backend.modules.visit.domain.entity.Visit;

/** Visita como a ferramenta a devolve ao modelo. O {@code id} é de uso interno e nunca vai ao usuário. */
public record VisitToolResult(
        Long id,
        String title,
        LocalDate date,
        String status,
        String diagnosis,
        String activities,
        String nextSteps) {

    public static VisitToolResult from(Visit visit) {
        return new VisitToolResult(visit.getId(), visit.getTitle(), visit.getDate(), visit.getStatus().name(),
                visit.getDiagnosis(), visit.getActivities(), visit.getNextSteps());
    }
}
