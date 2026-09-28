package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.model.CationBalance;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Relações entre bases e participação de Ca, Mg e K na CTC a pH 7,0")
public record CationBalanceResponse(
        @Schema(description = "Relação Ca/Mg") CationBalanceIndicatorResponse calciumMagnesiumRatio,
        @Schema(description = "Relação Ca/K") CationBalanceIndicatorResponse calciumPotassiumRatio,
        @Schema(description = "Relação Mg/K") CationBalanceIndicatorResponse magnesiumPotassiumRatio,
        @Schema(description = "Relação (Ca+Mg)/K") CationBalanceIndicatorResponse calciumPlusMagnesiumPotassiumRatio,
        @Schema(description = "Participação do Ca na CTC a pH 7,0 (%)") CationBalanceIndicatorResponse calciumSaturation,
        @Schema(description = "Participação do Mg na CTC a pH 7,0 (%)") CationBalanceIndicatorResponse magnesiumSaturation,
        @Schema(description = "Participação do K na CTC a pH 7,0 (%)") CationBalanceIndicatorResponse potassiumSaturation,
        @Schema(description = "Participação do K na CTC pela Tabela 5A (Cerrado: adequado 2 a 3%)") CationBalanceIndicatorResponse potassiumSaturationCerrado,
        @Schema(description = "Fita de cálculo, na ordem da conta") List<CalculationStepResponse> steps,
        MethodReferenceResponse method) {

    public static CationBalanceResponse from(CationBalance balance) {
        return new CationBalanceResponse(
                CationBalanceIndicatorResponse.from(balance.calciumMagnesiumRatio()),
                CationBalanceIndicatorResponse.from(balance.calciumPotassiumRatio()),
                CationBalanceIndicatorResponse.from(balance.magnesiumPotassiumRatio()),
                CationBalanceIndicatorResponse.from(balance.calciumPlusMagnesiumPotassiumRatio()),
                CationBalanceIndicatorResponse.from(balance.calciumSaturation()),
                CationBalanceIndicatorResponse.from(balance.magnesiumSaturation()),
                CationBalanceIndicatorResponse.from(balance.potassiumSaturation()),
                CationBalanceIndicatorResponse.from(balance.potassiumSaturationCerrado()),
                CalculationStepResponse.from(balance.steps()),
                MethodReferenceResponse.from(balance.method()));
    }
}
