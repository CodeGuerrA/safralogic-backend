package com.safralogic.backend.modules.agrocalculator.domain.dto;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.enums.LimingCrop;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.ProductPrice;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

/**
 * Entrada da calagem pela neutralização do Al e elevação de Ca+Mg (5ª Aproximação):
 * a amostra (com o Al trocável separado), a argila (%) e/ou o P-remanescente
 * (mg/L) para o Y, o mt (%) e o X (cmolc/dm3) da cultura, o PRNT e,
 * opcionalmente, a área, o modo de aplicação (nulo = 0-20 cm em área total) e a
 * cultura do Quadro 8.1 — que preenche o mt e o X não informados e traz o limite
 * de dose por aplicação e a observação do manual.
 */
public record AluminumCalciumMagnesiumLimingDomainRequest(
        SoilSample sample,
        BigDecimal clayPercent,
        BigDecimal remainingPhosphorus,
        BigDecimal maxAluminumSaturation,
        BigDecimal requiredCalciumMagnesium,
        BigDecimal limestonePrnt,
        BigDecimal areaHectares,
        LimeApplication application,
        LimingCrop crop,
        /** Preço do calcário para o custo da correção; nulo sem preço. */
        ProductPrice price) {

    public AluminumCalciumMagnesiumLimingDomainRequest(SoilSample sample, BigDecimal clayPercent,
            BigDecimal remainingPhosphorus, BigDecimal maxAluminumSaturation, BigDecimal requiredCalciumMagnesium,
            BigDecimal limestonePrnt, BigDecimal areaHectares, LimeApplication application, LimingCrop crop) {
        this(sample, clayPercent, remainingPhosphorus, maxAluminumSaturation, requiredCalciumMagnesium,
                limestonePrnt, areaHectares, application, crop, null);
    }
}
