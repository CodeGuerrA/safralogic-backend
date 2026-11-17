package com.safralogic.backend.modules.zarc.api.dto.response;

import java.time.LocalDate;

import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingEvaluationStatus;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "O veredito do ZARC sobre uma data de plantio")
public record PlantingEvaluationResponse(
        @Schema(description = "IN_WINDOW, OUT_OF_WINDOW, UNAVAILABLE (veja reason) ou PLAN_MISSING") PlantingEvaluationStatus status,
        LocalDate date,
        @Schema(description = "Decêndio da data, 1 a 36 (dec1 = 1 a 10 de janeiro)", nullable = true) Integer decendio,
        @Schema(description = "Risco do decêndio: 20, 30, 40, ou 0 fora da janela", nullable = true) Integer riskPercent,
        @Schema(description = "Portaria que publicou a janela", nullable = true) String ordinance,
        @Schema(description = "Ano-safra da tábua", nullable = true) String safra,
        @Schema(description = "Grupo de ciclo da cultivar avaliado", nullable = true) Integer cultivarCycleCode,
        @Schema(description = "SEQUEIRO ou IRRIGADO", nullable = true) String management,
        @Schema(description = "NM aplicado", nullable = true) Integer managementLevel,
        boolean managementLevelAssumed,
        @Schema(description = "Só em UNAVAILABLE: o que faltou para haver janela", nullable = true) PlantingWindowStatus reason) {

    public static PlantingEvaluationResponse from(PlantingEvaluation evaluation) {
        return new PlantingEvaluationResponse(evaluation.status(), evaluation.date(), evaluation.decendio(),
                evaluation.riskPercent(), evaluation.ordinance(), evaluation.safra(), evaluation.cultivarCycleCode(),
                evaluation.management(), evaluation.managementLevel(), evaluation.managementLevelAssumed(),
                evaluation.reason());
    }
}
