package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.model.SoilFertilityIndices;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * CTC efetiva, saturação por alumínio e sua classe vêm nulas quando o laudo
 * não traz o alumínio trocável separado - ausência de dado, não valor zero.
 * O mesmo vale para a PST quando o sódio não é informado.
 */
@Schema(description = "Índices do complexo sortivo, em cmolc/dm3 e %")
public record SoilFertilityIndicesResponse(
        @Schema(description = "Soma de bases (SB)", example = "4.00") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal sumOfBases,
        @Schema(description = "CTC efetiva (t)", example = "4.40") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal effectiveCec,
        @Schema(description = "CTC total a pH 7,0 (T)", example = "10.00") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal totalCec,
        @Schema(description = "Saturação por bases (V%)", example = "40.0") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal baseSaturation,
        @Schema(description = "Saturação por alumínio (m%)", example = "9.1") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal aluminumSaturation,
        @Schema(description = "Interpretação do m%", example = "LOW") String aluminumSaturationClass,
        @Schema(description = "Interpretação do m% por extenso", example = "Baixo (pouco prejudicial)") String aluminumSaturationDescription,
        @Schema(description = "Percentagem de sódio trocável (PST)", example = "6.7") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal sodiumSaturation,
        @Schema(description = "Interpretação da PST", example = "ATTENTION") String sodiumSaturationClass,
        @Schema(description = "Interpretação da PST por extenso", example = "Atenção: sódio elevado, acompanhar a área") String sodiumSaturationDescription,
        @Schema(description = "Fita de cálculo, na ordem da conta") List<CalculationStepResponse> steps,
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
                indices.sodiumSaturation(),
                indices.sodiumSaturationClass() == null ? null : indices.sodiumSaturationClass().name(),
                indices.sodiumSaturationClass() == null ? null : indices.sodiumSaturationClass().getDescription(),
                CalculationStepResponse.from(indices.steps()),
                MethodReferenceResponse.from(indices.method()));
    }
}
