package com.safralogic.backend.modules.zarc.api.dto.response;

import java.time.LocalDate;

import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.model.CultivarCycle;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCyclePlan;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Plano de plantio da safra com o veredito do ZARC sobre a data prevista")
public record PlantingPlanResponse(
        @Schema(description = "Safra do plano", nullable = true) Long cycleId,
        int cultivarCycleCode,
        @Schema(description = "Rótulo do grupo, como a tábua o chama (Grupo I, Perene...)") String cultivarCycleLabel,
        LocalDate plannedPlantingDate,
        PlantingEvaluationResponse evaluation) {

    public static PlantingPlanResponse from(Long cycleId, ZarcCyclePlan plan, PlantingEvaluation evaluation) {
        return new PlantingPlanResponse(cycleId, plan.cultivarCycleCode(),
                CultivarCycle.label(plan.cultivarCycleCode()), plan.plannedPlantingDate(),
                PlantingEvaluationResponse.from(evaluation));
    }
}
