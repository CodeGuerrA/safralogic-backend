package com.safralogic.backend.modules.cycle.api.dto.request;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Payload para iniciar um novo ciclo de cultura em um talhão")
public record CreateCycleRequest(

        @Schema(description = "Data de início do ciclo", example = "2025-10-01")
        @NotNull(message = "Start date is mandatory")
        LocalDate startDate
) {}
