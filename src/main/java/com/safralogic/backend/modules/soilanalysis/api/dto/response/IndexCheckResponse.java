package com.safralogic.backend.modules.soilanalysis.api.dto.response;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Conferência de um índice impresso no laudo contra o recalculado dos teores lidos")
public record IndexCheckResponse(
        @Schema(description = "Índice conferido", example = "ALUMINUM_SATURATION") String index,
        @Schema(description = "Valor recalculado a partir dos teores lidos", example = "90.43") BigDecimal calculated,
        @Schema(description = "Valor impresso no laudo", example = "73.2") BigDecimal declared,
        @Schema(description = "Diferença relativa, em %; nula quando o laudo imprime zero", example = "23.539") BigDecimal divergencePct,
        @Schema(description = "Veredito da conferência", example = "DIVERGENT") String status) {
}
