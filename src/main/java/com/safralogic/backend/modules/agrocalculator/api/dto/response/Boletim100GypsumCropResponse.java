package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.safralogic.backend.modules.agrocalculator.domain.enums.Boletim100GypsumCrop;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Cultura do Boletim 100 com o limite de saturação por alumínio para o gesso")
public record Boletim100GypsumCropResponse(
        @Schema(description = "Código da cultura", example = "COFFEE") String code,
        @Schema(description = "Nome da cultura", example = "Café") String label,
        @Schema(description = "Saturação por Al da camada de 20-40 cm acima da qual o gesso é indicado, em %", example = "50") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal maxAluminumSaturation) {

    public static Boletim100GypsumCropResponse from(Boletim100GypsumCrop crop) {
        return new Boletim100GypsumCropResponse(crop.name(), crop.getLabel(), crop.getMaxAluminumSaturation());
    }
}
