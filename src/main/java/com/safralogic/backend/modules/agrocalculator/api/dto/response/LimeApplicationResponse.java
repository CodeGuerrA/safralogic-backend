package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Modo de aplicação usado e os fatores que ajustaram a dose (QC = NC × SC/100 × PF/20)")
public record LimeApplicationResponse(
        @Schema(description = "Profundidade de incorporação (PF), em cm", example = "30") BigDecimal incorporationDepthCm,
        @Schema(description = "Superfície coberta (SC), em %", example = "100") BigDecimal coveredSurfacePercent,
        @Schema(description = "Fator de profundidade PF/20", example = "1.5") BigDecimal depthFactor,
        @Schema(description = "Fator de superfície SC/100", example = "1") BigDecimal surfaceFactor) {

    public static LimeApplicationResponse from(LimeApplication application) {
        return new LimeApplicationResponse(
                application.incorporationDepthCm(),
                application.coveredSurfacePercent(),
                application.depthFactor().stripTrailingZeros(),
                application.surfaceFactor().stripTrailingZeros());
    }
}
