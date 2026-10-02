package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;

/**
 * Custo da correção, em reais, com 2 casas (NBR 5891).
 *
 * @param pricePerTon preço do produto, R$/t
 * @param freightPerTon frete, R$/t; nulo quando não informado
 * @param deliveredPricePerTon preço posto na propriedade (produto + frete), R$/t
 * @param effectiveTonCost custo da tonelada efetiva (preço posto × 100 / PRNT), R$/t; só no calcário
 * @param costPerHectare dose aplicada × preço posto, R$/ha
 * @param totalCost total comprado × preço posto, R$; nulo sem área
 */
public record CorrectionCost(
        BigDecimal pricePerTon,
        BigDecimal freightPerTon,
        BigDecimal deliveredPricePerTon,
        BigDecimal effectiveTonCost,
        BigDecimal costPerHectare,
        BigDecimal totalCost) {
}
