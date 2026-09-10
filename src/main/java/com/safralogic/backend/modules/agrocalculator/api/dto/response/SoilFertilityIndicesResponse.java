package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.model.SoilFertilityIndices;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * CTC efetiva, saturação por alumínio e sua classe vêm nulas quando o laudo
 * não traz o alumínio trocável separado - ausência de dado, não valor zero.
 */
@Schema(description = "Índices do complexo sortivo, em cmolc/dm3 e %")
public record SoilFertilityIndicesResponse(
        @Schema(description = "Soma de bases (SB)", example = "4.00") BigDecimal sumOfBases,
        @Schema(description = "CTC efetiva (t)", example = "4.40") BigDecimal effectiveCec,
        @Schema(description = "CTC total a pH 7,0 (T)", example = "10.00") BigDecimal totalCec,
        @Schema(description = "Saturação por bases (V%)", example = "40.0") BigDecimal baseSaturation,
        @Schema(description = "Saturação por alumínio (m%)", example = "9.1") BigDecimal aluminumSaturation,
        @Schema(description = "Interpretação do m%", example = "LOW") String aluminumSaturationClass,
        @Schema(description = "Interpretação do m% por extenso", example = "Baixo (pouco prejudicial)") String aluminumSaturationDescription,
        MethodReferenceResponse method) {

    public static SoilFertilityIndicesResponse from(SoilFertilityIndices indices) {
        return new SoilFertilityIndicesResponse(
                indices.sumOfBases(),
                indices.effectiveCec(),
                indices.totalCec(),
                indices.baseSaturation(),
                indices.aluminumSaturation(),
                indices.aluminumSaturationClass() == null ? null : indices.aluminumSaturationClass().name(),
                indices.aluminumSaturationClass() == null ? null : indices.aluminumSaturationClass().getDescription(),
                MethodReferenceResponse.from(indices.method()));
    }
}
