package com.safralogic.backend.modules.cycle.domain.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.cycle.domain.enums.BreakEvenPriceSource;

/**
 * Oráculo: Hirakuri, M. H. Avaliação econômica da produção de soja para a safra 2013/14. Londrina: Embrapa
 * Soja, 2013 (Circular Técnica 102), tabela-síntese da p. 16, Londrina, sistema convencional:
 * produtividade 3.000 kg/ha (50 sc de 60 kg), saca a R$ 70,00, custo operacional R$ 1.533,95/ha,
 * receita bruta R$ 3.500,00/ha, lucro operacional R$ 1.966,05/ha, lucratividade 56,17%.
 * Aqui o talhão tem 10 ha, então os totais são dez vezes os valores por hectare.
 */
class SeasonResultTest {

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    @Test
    void reproducesTheEmbrapaExample() {
        SeasonResult result = SeasonResult.calculate(bd("15339.50"), 0, bd("10"), bd("500"), bd("70.00"), null);

        assertThat(result.costPerHectare()).isEqualByComparingTo("1533.95");
        assertThat(result.productivityBagsPerHectare()).isEqualByComparingTo("50.00");
        assertThat(result.grossRevenue()).isEqualByComparingTo("35000.00");
        assertThat(result.operationalProfit()).isEqualByComparingTo("19660.50");
        assertThat(result.profitabilityPercent()).isEqualByComparingTo("56.17");
    }

    @Test
    void derivesTheCostPerBagAndTheBreakEvenFromTheSameExample() {
        SeasonResult result = SeasonResult.calculate(bd("15339.50"), 0, bd("10"), bd("500"), bd("70.00"), null);

        // 1.533,95 / 50 = 30,679 (custo de cada saca); 1.533,95 / 70 = 21,913 sc/ha (lucro operacional zero)
        assertThat(result.costPerBag()).isEqualByComparingTo("30.68");
        assertThat(result.breakEvenBagsPerHectare()).isEqualByComparingTo("21.91");
    }

    @Test
    void roundsHalfEvenOnlyAtTheOutput() {
        // 100 / 3 ha = 33,333...; 0,125 por hectare arredonda para 0,12 (meio para o par, NBR 5891)
        SeasonResult thirds = SeasonResult.calculate(bd("100"), 0, bd("3"), null, null, null);
        SeasonResult half = SeasonResult.calculate(bd("0.25"), 0, bd("2"), null, null, null);

        assertThat(thirds.costPerHectare()).isEqualByComparingTo("33.33");
        assertThat(half.costPerHectare()).isEqualByComparingTo("0.12");
    }

    @Test
    void withoutThePrice_onlyCostAndProductivityAreShown() {
        SeasonResult result = SeasonResult.calculate(bd("15339.50"), 0, bd("10"), bd("500"), null, null);

        assertThat(result.costPerHectare()).isEqualByComparingTo("1533.95");
        assertThat(result.productivityBagsPerHectare()).isEqualByComparingTo("50.00");
        assertThat(result.costPerBag()).isEqualByComparingTo("30.68");
        assertThat(result.grossRevenue()).isNull();
        assertThat(result.operationalProfit()).isNull();
        assertThat(result.profitabilityPercent()).isNull();
        assertThat(result.breakEvenBagsPerHectare()).isNull();
    }

    @Test
    void beforeTheHarvest_onlyTheCostPerHectareIsShown() {
        SeasonResult result = SeasonResult.calculate(bd("2000"), 3, bd("10"), null, null, null);

        assertThat(result.totalCost()).isEqualByComparingTo("2000.00");
        assertThat(result.costPerHectare()).isEqualByComparingTo("200.00");
        assertThat(result.operationsWithoutCost()).isEqualTo(3);
        assertThat(result.productivityBagsPerHectare()).isNull();
        assertThat(result.costPerBag()).isNull();
    }

    @Test
    void withoutAnyCost_theCostNumbersStayEmptyButTheHarvestShows() {
        SeasonResult result = SeasonResult.calculate(null, 2, bd("10"), bd("500"), bd("70"), null);

        assertThat(result.totalCost()).isNull();
        assertThat(result.costPerHectare()).isNull();
        assertThat(result.costPerBag()).isNull();
        assertThat(result.operationalProfit()).isNull();
        assertThat(result.productivityBagsPerHectare()).isEqualByComparingTo("50.00");
        assertThat(result.grossRevenue()).isEqualByComparingTo("35000.00");
    }

    @Test
    void aLostHarvest_hasNoCostPerBagAndNoProfitability() {
        // Zero saca é colheita perdida, não dado faltando: produtividade zero, receita zero, prejuízo do custo.
        SeasonResult result = SeasonResult.calculate(bd("1000"), 0, bd("10"), BigDecimal.ZERO, bd("70"), null);

        assertThat(result.productivityBagsPerHectare()).isEqualByComparingTo("0.00");
        assertThat(result.grossRevenue()).isEqualByComparingTo("0.00");
        assertThat(result.operationalProfit()).isEqualByComparingTo("-1000.00");
        assertThat(result.costPerBag()).isNull();
        assertThat(result.profitabilityPercent()).isNull();
    }

    @Test
    void withoutArea_nothingPerHectare() {
        SeasonResult result = SeasonResult.calculate(bd("1000"), 0, null, bd("500"), bd("70"), null);

        assertThat(result.costPerHectare()).isNull();
        assertThat(result.productivityBagsPerHectare()).isNull();
        assertThat(result.breakEvenBagsPerHectare()).isNull();
        assertThat(result.costPerBag()).isEqualByComparingTo("2.00");
    }

    // ---- preço esperado: o ponto de equilíbrio antes da colheita (Embrapa Soja, CT 102, e CT 126: PEha = CT/ha ÷ preço) ----

    @Test
    void beforeTheHarvest_theExpectedPriceGivesTheBreakEven() {
        SeasonResult result = SeasonResult.calculate(bd("15339.50"), 0, bd("10"), null, null, bd("70.00"));

        assertThat(result.breakEvenBagsPerHectare()).isEqualByComparingTo("21.91");
        assertThat(result.breakEvenPriceSource()).isEqualTo(BreakEvenPriceSource.EXPECTED);
        assertThat(result.expectedSalePricePerBag()).isEqualByComparingTo("70.00");
    }

    @Test
    void theExpectedPrice_neverProjectsRevenueOrProfit() {
        SeasonResult result = SeasonResult.calculate(bd("15339.50"), 0, bd("10"), null, null, bd("70.00"));

        assertThat(result.grossRevenue()).isNull();
        assertThat(result.operationalProfit()).isNull();
        assertThat(result.profitabilityPercent()).isNull();
    }

    @Test
    void theHarvestPrice_winsOverTheExpectedOne() {
        SeasonResult result = SeasonResult.calculate(bd("15339.50"), 0, bd("10"), bd("500"), bd("70.00"),
                bd("100.00"));

        assertThat(result.breakEvenBagsPerHectare()).isEqualByComparingTo("21.91");
        assertThat(result.breakEvenPriceSource()).isEqualTo(BreakEvenPriceSource.HARVEST);
        assertThat(result.grossRevenue()).isEqualByComparingTo("35000.00");
    }

    @Test
    void withoutAnyPrice_noBreakEvenAndNoSource() {
        SeasonResult result = SeasonResult.calculate(bd("15339.50"), 0, bd("10"), null, null, null);

        assertThat(result.breakEvenBagsPerHectare()).isNull();
        assertThat(result.breakEvenPriceSource()).isNull();
    }

    @Test
    void expectedPriceWithoutCost_noBreakEvenAndNoSource() {
        SeasonResult result = SeasonResult.calculate(null, 2, bd("10"), null, null, bd("70.00"));

        assertThat(result.breakEvenBagsPerHectare()).isNull();
        assertThat(result.breakEvenPriceSource()).isNull();
    }

    @Test
    void expectedPriceWithoutArea_noBreakEvenAndNoSource() {
        SeasonResult result = SeasonResult.calculate(bd("1000"), 0, null, null, null, bd("70.00"));

        assertThat(result.breakEvenBagsPerHectare()).isNull();
        assertThat(result.breakEvenPriceSource()).isNull();
    }
}
