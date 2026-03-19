package com.safralogic.backend.modules.visit.api.dto.response;

import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Item de diagnóstico com dados desnormalizados do catálogo")
public record DiagnosticoItemResponse(

        @Schema(description = "ID do item no catálogo AgriLibrary", example = "42") Long agrilibraryId,

        @Schema(description = "Nível de incidência", example = "SEVERO") SeverityLevel nivel

) {
}
