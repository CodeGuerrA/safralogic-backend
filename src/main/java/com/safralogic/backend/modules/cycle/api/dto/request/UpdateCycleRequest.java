package com.safralogic.backend.modules.cycle.api.dto.request;

import java.time.LocalDate;

import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Payload para editar ou encerrar um ciclo de cultura. Apenas campos informados serão atualizados.")
public record UpdateCycleRequest(

        @Schema(description = "Novo nome do ciclo (opcional)", example = "Safra Soja 2025/26 - Ajuste",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String name,

        @Schema(description = "Nova data de início (opcional)", example = "2025-10-15",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        LocalDate startDate,

        @Schema(description = "Novo status. Use COMPLETED para encerrar o ciclo.",
                example = "COMPLETED", allowableValues = {"COMPLETED"},
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        CycleStatus status
) {}
