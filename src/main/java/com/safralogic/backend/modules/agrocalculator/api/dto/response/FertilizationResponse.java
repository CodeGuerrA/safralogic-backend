package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.math.BigDecimal;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.model.FertilizationRecommendation;
import com.safralogic.backend.modules.agrocalculator.domain.model.NutrientDose;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Adubação de soja ou milho pelo manual da região, a partir das classes da camada")
public record FertilizationResponse(
        @Schema(example = "CERRADO") String region,
        @Schema(description = "Nome completo do manual da região") String manual,
        @Schema(example = "CORN") String crop,
        @Schema(example = "Milho") String cropLabel,
        List<DoseResponse> doses,
        @Schema(description = "O que foi assumido") List<String> assumptions) {

    public record DoseResponse(
            @Schema(example = "P2O5") String nutrient,
            @Schema(example = "P₂O₅") String nutrientLabel,
            @Schema(example = "Manutenção (sulco)") String stage,
            @Schema(description = "kg/ha; igual ao máximo quando o manual dá um número") BigDecimal minimum,
            @Schema(description = "kg/ha; maior que o mínimo quando o manual dá uma faixa") BigDecimal maximum,
            String source,
            String note,
            @Schema(description = "Por que não há dose") String reason) {

        static DoseResponse from(NutrientDose dose) {
            return new DoseResponse(dose.nutrient().name(), dose.nutrient().getLabel(), dose.stage(), dose.minimum(),
                    dose.maximum(), dose.source(), dose.note(), dose.reason());
        }
    }

    public static FertilizationResponse from(FertilizationRecommendation recommendation) {
        return new FertilizationResponse(recommendation.region() == null ? null : recommendation.region().name(),
                recommendation.manual(), recommendation.crop() == null ? null : recommendation.crop().name(),
                recommendation.crop() == null ? null : recommendation.crop().getLabel(),
                recommendation.doses().stream().map(DoseResponse::from).toList(), recommendation.assumptions());
    }
}
