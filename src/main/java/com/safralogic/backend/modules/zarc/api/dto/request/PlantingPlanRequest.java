package com.safralogic.backend.modules.zarc.api.dto.request;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Plano de plantio da safra: grupo de ciclo da cultivar e data prevista")
public record PlantingPlanRequest(
        @NotNull @Schema(description = "Código do ciclo da tábua (Cod_Ciclo), um dos que a janela do talhão mostra",
                example = "20") Integer cultivarCycleCode,
        @NotNull @Schema(description = "Data prevista do plantio, yyyy-MM-dd", example = "2026-10-25") LocalDate plannedPlantingDate) {
}
