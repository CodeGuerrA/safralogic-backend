package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Região de manual da UF e o método de calagem que o manual dela indica")
public record SoilRegionResponse(
        @Schema(description = "SOUTH, CERRADO, SAO_PAULO ou UNDEFINED", example = "CERRADO") String region,
        @Schema(description = "Método de calagem do manual da região; ausente quando a região é indefinida", example = "LIMING_BASE_SATURATION") String limingMethod) {

    public static SoilRegionResponse from(SoilRegion region) {
        return new SoilRegionResponse(region.name(),
                region.getLimingMethod() == null ? null : region.getLimingMethod().name());
    }
}
