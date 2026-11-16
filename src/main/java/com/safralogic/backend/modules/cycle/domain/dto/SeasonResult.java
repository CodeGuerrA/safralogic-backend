package com.safralogic.backend.modules.cycle.domain.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.safralogic.backend.modules.cycle.domain.enums.BreakEvenPriceSource;

/**
 * Resultado econômico de uma safra. Cada número é nulo quando falta o dado de que ele depende, para a tela
 * não mostrar zero no lugar de "não informado". Valores com 2 casas, arredondados só na saída.
 *
 * <p>
 * A conta sai de {@link #calculate}, pelas fórmulas da Embrapa Soja (Hirakuri, M. H. Avaliação econômica da
 * produção de soja para a safra 2013/14. Londrina: Embrapa Soja, 2013. Circular Técnica 102):
 * <ul>
 * <li>receita bruta RB = Y × P (fórmula 1), Y em sacas de 60 kg e P em R$/sc;</li>
 * <li>custo operacional COP = soma dos custos lançados nas operações (fórmula 2, CT = COP);</li>
 * <li>lucro operacional LO = RB − COP (fórmula 3);</li>
 * <li>lucratividade LUC = LO / RB × 100 (fórmula 5);</li>
 * <li>ponto de equilíbrio: a produtividade em que LO = 0, ou seja, Y = COP/ha ÷ P (derivado da fórmula 3).</li>
 * </ul>
 * O ponto de equilíbrio usa o preço da colheita e, sem ele, o preço esperado digitado antes da colheita (a
 * Circular Técnica 126 da Embrapa Soja também calcula a produtividade de equilíbrio com o preço de venda esperado).
 * Receita, lucro e lucratividade só existem com a colheita real: o preço esperado nunca projeta receita.
 * As sacas vêm do romaneio, já com o desconto de umidade e impureza do comprador.
 *
 * <p>
 * Arredondamento: meio para o par (NBR 5891), 2 casas, só na saída; as contas internas usam 10 casas. Fica
 * aqui, e não no {@code AgronomicRounding} da calculadora, porque o domínio de um módulo não importa outro
 * módulo.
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
 * @param expectedSalePricePerBag    preço esperado da saca, R$ (digitado antes da colheita)
 * @param breakEvenPriceSource       qual preço o ponto de equilíbrio usou; nulo quando ele não foi calculado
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
        BigDecimal breakEvenBagsPerHectare,
        BigDecimal expectedSalePricePerBag,
        BreakEvenPriceSource breakEvenPriceSource) {

    private static final RoundingMode ROUNDING = RoundingMode.HALF_EVEN;
    private static final int OUTPUT_SCALE = 2;
    private static final int WORK_SCALE = 10;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public static SeasonResult calculate(BigDecimal totalCost, long operationsWithoutCost, BigDecimal areaHectares,
            BigDecimal harvestedBags, BigDecimal salePricePerBag, BigDecimal expectedSalePricePerBag) {
        BigDecimal costPerHectare = divide(totalCost, areaHectares);
        BigDecimal grossRevenue = multiply(harvestedBags, salePricePerBag);
        BigDecimal operationalProfit = grossRevenue == null || totalCost == null ? null
                : grossRevenue.subtract(totalCost);

        BigDecimal breakEvenPrice = salePricePerBag != null ? salePricePerBag : expectedSalePricePerBag;
        BigDecimal breakEven = round(divide(costPerHectare, breakEvenPrice));

        return new SeasonResult(
                round(totalCost),
                operationsWithoutCost,
                areaHectares,
                harvestedBags,
                salePricePerBag,
                round(costPerHectare),
                round(divide(harvestedBags, areaHectares)),
                round(divide(totalCost, harvestedBags)),
                round(grossRevenue),
                round(operationalProfit),
                round(multiply(divide(operationalProfit, grossRevenue), HUNDRED)),
                breakEven,
                expectedSalePricePerBag,
                breakEven == null ? null
                        : salePricePerBag != null ? BreakEvenPriceSource.HARVEST : BreakEvenPriceSource.EXPECTED);
    }

    /** Nulo quando falta um dos lados ou o divisor é zero (sem área, sem saca, sem receita). */
    private static BigDecimal divide(BigDecimal dividend, BigDecimal divisor) {
        if (dividend == null || divisor == null || divisor.signum() == 0) {
            return null;
        }
        return dividend.divide(divisor, WORK_SCALE, ROUNDING);
    }

    private static BigDecimal multiply(BigDecimal left, BigDecimal right) {
        return left == null || right == null ? null : left.multiply(right);
    }

    private static BigDecimal round(BigDecimal value) {
        return value == null ? null : value.setScale(OUTPUT_SCALE, ROUNDING);
    }
}
