package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.safralogic.backend.modules.agrocalculator.domain.enums.LimingCrop;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Cultura do Quadro 8.1 da 5ª Aproximação (MG) com os parâmetros de calagem")
public record LimingCropResponse(
        @Schema(description = "Código da cultura", example = "COFFEE") String code,
        @Schema(description = "Nome da cultura", example = "Café") String label,
        @Schema(description = "Grupo do Quadro 8.1", example = "Plantas industriais") String group,
        @Schema(description = "Saturação por Al máxima tolerada (mt), em %", example = "25") int maxAluminumSaturation,
        @Schema(description = "Ca+Mg exigido (X), em cmolc/dm3", example = "3.5") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal requiredCalciumMagnesium,
        @Schema(description = "Saturação por bases esperada (Ve), em %", example = "60") int targetBaseSaturation,
        @Schema(description = "Limite de calcário por aplicação, em t/ha; ausente quando o manual não limita", example = "10") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal maxDosePerApplicationTons,
        @Schema(description = "Observação do manual; ausente quando não há") String note) {

    public static LimingCropResponse from(LimingCrop crop) {
        return new LimingCropResponse(
                crop.name(),
                crop.getLabel(),
                crop.getGroup(),
                crop.getMaxAluminumSaturation(),
                crop.getRequiredCalciumMagnesium(),
                crop.getTargetBaseSaturation(),
                crop.getMaxDosePerApplicationTons(),
                crop.getNote());
    }
}
