package com.safralogic.backend.modules.agrocalculator.api.dto.response;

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
                MethodReferenceResponse.from(balance.method()));
    }
}
