package com.safralogic.backend.modules.soilanalysis.api.dto.response;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

/** Um teor como o laudo imprime, para a revisão mostrar sem reconverter. */
@Schema(description = "Teor como impresso no laudo: número e unidade")
public record LayerReadingResponse(
        @Schema(description = "Campo (EditableLayerField)", example = "POTASSIUM") String field,
        @Schema(description = "Número como impresso", example = "78") BigDecimal value,
        @Schema(description = "Unidade do laudo (LayerReadingUnit)", example = "MG_DM3") String unit) {
}
