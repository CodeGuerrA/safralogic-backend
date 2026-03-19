package com.safralogic.backend.modules.visit.api.dto.request;

import jakarta.validation.constraints.NotNull;

import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Item de diagnóstico vinculado ao catálogo AgriLibrary")
public record DiagnosticoItemRequest(

                @NotNull @Schema(description = "ID do item no catálogo AgriLibrary", example = "42") Long agrilibraryId,

                @NotNull @Schema(description = "Nível de incidência", example = "SEVERO", allowableValues = {
                                "LEVE", "MODERADO", "SEVERO" }) SeverityLevel nivel) {
}
