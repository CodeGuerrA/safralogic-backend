package com.safralogic.backend.modules.visit.api.dto.response;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Item diagnóstico vinculado à visita técnica")
public record DiagnosticItemResponse(

        @Schema(description = "ID do item na Biblioteca Agrícola") Long id,
        @Schema(description = "Nome do item (praga, doença ou deficiência)") String name,
        @Schema(description = "Tipo: PEST, DISEASE ou DEFICIENCY") AgriculturalLibraryType type,
        @Schema(description = "Nível de severidade: LEVE, MODERADO ou SEVERO") @JsonProperty("nivel") SeverityLevel severity
) {}
