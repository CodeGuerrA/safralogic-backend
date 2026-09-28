package com.safralogic.backend.modules.soilanalysis.api.dto.response;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Um campo corrigido na revisão e o valor que a leitura tinha gravado. Lista e
 * não mapa: com non_null no Jackson, um original nulo (o laudo não trazia o teor)
 * sumiria de um mapa e a correção ficaria invisível.
 */
@Schema(description = "Campo corrigido na revisão, com o valor lido originalmente")
public record EditedFieldResponse(
        @Schema(description = "Campo (EditableLayerField)", example = "ALUMINUM") String field,
        @Schema(description = "Valor que a leitura gravou; ausente quando o laudo não trazia", example = "15")
        BigDecimal originalValue) {
}
