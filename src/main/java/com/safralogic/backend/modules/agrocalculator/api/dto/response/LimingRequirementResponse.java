package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.model.LimingRequirement;

import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Necessidade de calagem e os índices que entraram na conta")
public record LimingRequirementResponse(
        @Schema(description = "Saturação por bases atual (V1), em %", example = "40.0") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal currentBaseSaturation,
        @Schema(description = "Saturação por bases desejada (V2), em %", example = "70.0") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal targetBaseSaturation,
        @Schema(description = "CTC total a pH 7,0 (T), em cmolc/dm3", example = "10.00") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal totalCec,
        @Schema(description = "Fator de correção do PRNT (f = 100/PRNT)", example = "1.18") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal correctionFactor,
        @Schema(description = "NC de referência do manual (0-20 cm, área total, já corrigida pelo PRNT), em t/ha", example = "3.53") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal referenceDosePerHectareTons,
        @Schema(description = "Modo de aplicação e fatores de ajuste") LimeApplicationResponse application,
        @Schema(description = "Quantidade a aplicar, ajustada pela profundidade e pela superfície, em t/ha", example = "3.53") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal dosePerHectareTons,
        @Schema(description = "Total para a área informada, em toneladas", example = "425.37") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal totalTons,
        @Schema(description = "Aviso quando o método não é o usual da região da propriedade") String regionWarning,
        @Schema(description = "Custo pela dose aplicada e o preço informado; ausente sem preço") CorrectionCostResponse cost,
        @Schema(description = "Fita de cálculo, na ordem da conta") List<CalculationStepResponse> steps,
        MethodReferenceResponse method) {

    public static LimingRequirementResponse from(LimingRequirement requirement, SoilRegion region) {
        return new LimingRequirementResponse(
                requirement.currentBaseSaturation(),
                requirement.targetBaseSaturation(),
                requirement.totalCec(),
                requirement.correctionFactor(),
                requirement.referenceDosePerHectareTons(),
                LimeApplicationResponse.from(requirement.application()),
                requirement.dosePerHectareTons(),
                requirement.totalTons(),
                region.methodWarning(requirement.method()),
                CorrectionCostResponse.from(requirement.cost()),
                CalculationStepResponse.from(requirement.steps()),
                MethodReferenceResponse.from(requirement.method()));
    }
}
