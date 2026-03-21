package com.safralogic.backend.modules.visit.api.dto.request;

import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Item diagnóstico vinculado a uma visita técnica")
public record DiagnosticItemRequest(

        @NotBlank
        @Schema(description = "Nome do item na Biblioteca Agrícola", example = "Ferrugem Asiática")
        String name,

        @NotNull
        @Schema(description = "Nível de severidade observado", example = "MODERADO")
        SeverityLevel nivel
) {}
