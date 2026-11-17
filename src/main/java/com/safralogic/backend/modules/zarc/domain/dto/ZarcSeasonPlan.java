package com.safralogic.backend.modules.zarc.domain.dto;

import java.time.LocalDate;

/**
 * O plano de plantio de uma safra para quem lê de fora do ZARC (o relatório): o grupo de cultivar, a data prevista e
 * o veredito do ZARC. {@code evaluation} vale para a data do plantio lançado quando há, e para a prevista quando não.
 */
public record ZarcSeasonPlan(
        int cultivarCycleCode,
        String cultivarCycleLabel,
        LocalDate plannedPlantingDate,
        PlantingEvaluation evaluation) {
}
