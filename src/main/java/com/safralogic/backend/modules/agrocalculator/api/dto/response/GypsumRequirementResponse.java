package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.model.GypsumRequirement;

import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Necessidade de gesso agrícola e indicação pela camada subsuperficial")
public record GypsumRequirementResponse(
        @Schema(description = "Dose de gesso, em kg/ha", example = "1750") BigDecimal dosePerHectareKg,
        @Schema(description = "Total para a área informada, em kg", example = "210875") BigDecimal totalKg,
        @Schema(description = "RECOMMENDED, NOT_RECOMMENDED ou UNDETERMINED", example = "RECOMMENDED") String recommendation,
        @Schema(description = "Justificativa da indicação", example = "Saturação por alumínio de 25% na subsuperfície, acima do limite de 20%.") String recommendationReason,
        @Schema(description = "Aviso quando o método não é o usual da região da propriedade") String regionWarning,
        MethodReferenceResponse method) {

    public static GypsumRequirementResponse from(GypsumRequirement requirement, SoilRegion region) {
        return new GypsumRequirementResponse(
                requirement.dosePerHectareKg(),
                requirement.totalKg(),
                requirement.recommendation().name(),
                requirement.recommendationReason(),
                region.methodWarning(requirement.method()),
                MethodReferenceResponse.from(requirement.method()));
    }
}
