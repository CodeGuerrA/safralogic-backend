package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.model.LimingRequirement;

import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Necessidade de calagem e os índices que entraram na conta")
public record LimingRequirementResponse(
        @Schema(description = "Saturação por bases atual (V1), em %", example = "40.0") BigDecimal currentBaseSaturation,
        @Schema(description = "Saturação por bases desejada (V2), em %", example = "70.0") BigDecimal targetBaseSaturation,
        @Schema(description = "CTC total a pH 7,0 (T), em cmolc/dm3", example = "10.00") BigDecimal totalCec,
        @Schema(description = "Fator de correção do PRNT (f = 100/PRNT)", example = "1.18") BigDecimal correctionFactor,
        @Schema(description = "Dose de calcário, em t/ha", example = "3.53") BigDecimal dosePerHectareTons,
        @Schema(description = "Total para a área informada, em toneladas", example = "425.37") BigDecimal totalTons,
        @Schema(description = "Aviso quando o método não é o usual da região da propriedade") String regionWarning,
        MethodReferenceResponse method) {

    public static LimingRequirementResponse from(LimingRequirement requirement, SoilRegion regiao) {
        return new LimingRequirementResponse(
                requirement.currentBaseSaturation(),
                requirement.targetBaseSaturation(),
                requirement.totalCec(),
                requirement.correctionFactor(),
                requirement.dosePerHectareTons(),
                requirement.totalTons(),
                regiao.avisoDeMetodo(requirement.method()),
                MethodReferenceResponse.from(requirement.method()));
    }
}
