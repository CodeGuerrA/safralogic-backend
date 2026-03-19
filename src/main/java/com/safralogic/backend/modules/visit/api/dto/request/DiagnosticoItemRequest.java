package com.safralogic.backend.modules.visit.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Item de diagnóstico vinculado ao catálogo AgriLibrary")
public record DiagnosticoItemRequest(

        @NotNull
        @Schema(description = "ID do item no catálogo AgriLibrary", example = "42")
        Long agrilibraryId,

        @NotBlank
        @Schema(description = "Nível de incidência", example = "ALTO", allowableValues = {"BAIXO", "MEDIO", "ALTO"})
        String nivel
) {}
