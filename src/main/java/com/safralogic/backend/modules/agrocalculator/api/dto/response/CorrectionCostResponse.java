package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.safralogic.backend.modules.agrocalculator.domain.model.CorrectionCost;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Custo da correção pela dose aplicada e o preço informado, em reais")
public record CorrectionCostResponse(
        @Schema(description = "Preço do produto, R$/t", example = "180.00") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal pricePerTon,
        @Schema(description = "Frete, R$/t; ausente quando não informado", example = "20.00") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal freightPerTon,
        @Schema(description = "Preço posto na propriedade (produto + frete), R$/t", example = "200.00") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal deliveredPricePerTon,
        @Schema(description = "Custo da tonelada efetiva, (preço posto) × 100 / PRNT, R$/t; só no calcário", example = "250.00") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal effectiveTonCost,
        @Schema(description = "Custo por hectare, R$/ha", example = "1124.00") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal costPerHectare,
        @Schema(description = "Custo do talhão, R$; ausente sem área", example = "13544.00") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal totalCost) {

    public static CorrectionCostResponse from(CorrectionCost cost) {
        return cost == null ? null
                : new CorrectionCostResponse(cost.pricePerTon(), cost.freightPerTon(), cost.deliveredPricePerTon(),
                        cost.effectiveTonCost(), cost.costPerHectare(), cost.totalCost());
    }
}
