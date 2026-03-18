package com.safralogic.backend.modules.cycle.api.dto.request;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Payload para iniciar um novo ciclo de cultura em um talhão")
public record CreateCycleRequest(

        @Schema(description = "Nome do ciclo", example = "Safra Soja 2025/26")
        @NotBlank(message = "Name is mandatory")
        @Size(max = 100, message = "Name must have a maximum of 100 characters")
        String name,

        @Schema(description = "Data de início do ciclo", example = "2025-10-01")
        @NotNull(message = "Start date is mandatory")
        LocalDate startDate
) {}
