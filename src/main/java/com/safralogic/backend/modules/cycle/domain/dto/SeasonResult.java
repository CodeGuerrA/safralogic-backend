package com.safralogic.backend.modules.cycle.domain.dto;

import java.math.BigDecimal;

/**
 * Resultado econômico de uma safra. Cada número é nulo quando falta o dado de que ele depende, para a tela
 * não mostrar zero no lugar de "não informado". Valores com 2 casas, arredondados só na saída.
 *
 * @param totalCost                  soma dos custos das operações, R$
 * @param operationsWithoutCost      operações da safra sem custo informado
 * @param areaHectares               área usada nas contas por hectare (a colhida ou, antes dela, a do talhão)
 * @param harvestedBags              sacas de 60 kg do romaneio
 * @param salePricePerBag            preço da saca, R$
 * @param costPerHectare             custo operacional por hectare, R$/ha
 * @param productivityBagsPerHectare produtividade, sc/ha
 * @param costPerBag                 custo de cada saca colhida, R$/sc
 * @param grossRevenue               receita bruta, R$
 * @param operationalProfit          lucro operacional, R$
 * @param profitabilityPercent       lucratividade, % da receita
 * @param breakEvenBagsPerHectare    produtividade em que o lucro operacional é zero, sc/ha
 */
public record SeasonResult(
        BigDecimal totalCost,
        long operationsWithoutCost,
        BigDecimal areaHectares,
        BigDecimal harvestedBags,
        BigDecimal salePricePerBag,
        BigDecimal costPerHectare,
        BigDecimal productivityBagsPerHectare,
        BigDecimal costPerBag,
        BigDecimal grossRevenue,
        BigDecimal operationalProfit,
        BigDecimal profitabilityPercent,
        BigDecimal breakEvenBagsPerHectare) {
}
