package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonFormat;

import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Modo de aplicação usado e os fatores que ajustaram a dose (QC = NC × SC/100 × PF/20)")
public record LimeApplicationResponse(
        @Schema(description = "Profundidade de incorporação (PF), em cm", example = "30") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal incorporationDepthCm,
        @Schema(description = "Superfície coberta (SC), em %", example = "100") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal coveredSurfacePercent,
        @Schema(description = "Fator de profundidade PF/20", example = "1.5") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal depthFactor,
        @Schema(description = "Fator de superfície SC/100", example = "1") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal surfaceFactor) {

    public static LimeApplicationResponse from(LimeApplication application) {
        return new LimeApplicationResponse(
                application.incorporationDepthCm(),
                application.coveredSurfacePercent(),
                application.depthFactor().stripTrailingZeros(),
                application.surfaceFactor().stripTrailingZeros());
    }
}
