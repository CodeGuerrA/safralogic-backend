package com.safralogic.backend.modules.zarc.domain.dto;

import java.time.LocalDate;

import com.safralogic.backend.modules.zarc.domain.enums.PlantingEvaluationStatus;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;

/**
 * A avaliação de uma data de plantio contra a janela do ZARC do talhão. É o que os outros módulos recebem (por isso
 * só carrega texto, números e enums): o decêndio da data, o risco dele (0 é fora da janela) e de onde veio o
 * veredito, ou o motivo de não haver veredito.
 *
 * {@code reason} só vem em UNAVAILABLE. Nos estados sem janela, os campos da tábua ficam nulos.
 */
public record PlantingEvaluation(
        PlantingEvaluationStatus status,
        LocalDate date,
        Integer decendio,
        Integer riskPercent,
        String ordinance,
        String safra,
        Integer cultivarCycleCode,
        String management,
        Integer managementLevel,
        boolean managementLevelAssumed,
        PlantingWindowStatus reason) {

    public static PlantingEvaluation unavailable(LocalDate date, PlantingWindowStatus reason, String management,
            Integer cultivarCycleCode) {
        return new PlantingEvaluation(PlantingEvaluationStatus.UNAVAILABLE, date, null, null, null, null,
                cultivarCycleCode, management, null, false, reason);
    }

    public static PlantingEvaluation planMissing(LocalDate date) {
        return new PlantingEvaluation(PlantingEvaluationStatus.PLAN_MISSING, date, null, null, null, null, null,
                null, null, false, null);
    }
}
