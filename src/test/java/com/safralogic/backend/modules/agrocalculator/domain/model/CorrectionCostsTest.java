package com.safralogic.backend.modules.agrocalculator.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;

/**
 * Custo da correção (CALC-10): sempre sobre a dose aplicada já arredondada (a que se compra)
 * e o preço posto na propriedade (preço + frete). A tonelada efetiva, (preço posto) × 100 /
 * PRNT, é a prática brasileira para comparar calcários de PRNT diferentes (Gismonti, 2011;
 * Aegro). Dinheiro com 2 casas, arredondado só no fim pela NBR 5891 (a mesma regra das doses).
 */
class CorrectionCostsTest {

    private static BigDecimal d(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    /* O exemplo do card: 5,62 t/ha × R$ 180,00/t = R$ 1.011,60/ha. */
    @Test
    void lime_costPerHectare_isTheAppliedDoseTimesThePrice() {
        CorrectionCosts.Priced priced = CorrectionCosts.lime(ProductPrice.of(d("180"), null), d("80"), d("5.62"),
                null);

        assertThat(priced.cost().costPerHectare()).isEqualByComparingTo("1011.60");
        assertThat(priced.cost().totalCost()).isNull();
        assertThat(priced.steps()).extracting(CalculationStep::substitution)
                .contains("5,62 × 180 = 1.011,60");
    }

    /* Frete soma no preço posto: 180 + 20 = 200; tonelada efetiva com PRNT 80 = 200 × 100 / 80 = 250,00. */
    @Test
    void lime_freight_andEffectiveTon() {
        CorrectionCosts.Priced priced = CorrectionCosts.lime(ProductPrice.of(d("180"), d("20")), d("80"),
                d("5.62"), d("67.72"));

        assertThat(priced.cost().deliveredPricePerTon()).isEqualByComparingTo("200.00");
        assertThat(priced.cost().effectiveTonCost()).isEqualByComparingTo("250.00");
        // 5,62 × 200 = 1.124,00/ha; o talhão parte do total comprado: 67,72 × 200 = 13.544,00
        assertThat(priced.cost().costPerHectare()).isEqualByComparingTo("1124.00");
        assertThat(priced.cost().totalCost()).isEqualByComparingTo("13544.00");
        assertThat(priced.steps()).extracting(CalculationStep::label).containsExactly(
                "Preço posto na propriedade", "Custo da tonelada efetiva", "Custo por hectare", "Custo do talhão");
        assertThat(priced.steps()).extracting(CalculationStep::substitution).containsExactly(
                "180 + 20 = 200,00", "200 × 100 / 80 = 250,00", "5,62 × 200 = 1.124,00", "67,72 × 200 = 13.544,00");
        assertThat(priced.steps()).extracting(CalculationStep::unit).containsExactly("R$/t", "R$/t", "R$/ha", "R$");
    }

    /* PRNT 90: 200 × 100 / 90 = 222,222… → 222,22 (NBR 5891); a fita mostra o exato antes da seta. */
    @Test
    void effectiveTon_isRoundedOnlyAtTheEnd() {
        CorrectionCosts.Priced priced = CorrectionCosts.lime(ProductPrice.of(d("200"), null), d("90"), d("3"),
                null);

        assertThat(priced.cost().effectiveTonCost()).isEqualByComparingTo("222.22");
        assertThat(priced.steps().get(0).substitution()).isEqualTo("200 × 100 / 90 = 222,2222 → 222,22");
    }

    /* Gesso em kg: 1.750 kg/ha ÷ 1.000 × R$ 150/t = R$ 262,50/ha; 210.875 kg ÷ 1.000 × 150 = R$ 31.631,25. */
    @Test
    void gypsum_convertsKilogramsToTons() {
        CorrectionCosts.Priced priced = CorrectionCosts.gypsum(ProductPrice.of(d("150"), null), d("1750"),
                d("210875"));

        assertThat(priced.cost().costPerHectare()).isEqualByComparingTo("262.50");
        assertThat(priced.cost().totalCost()).isEqualByComparingTo("31631.25");
        assertThat(priced.cost().effectiveTonCost()).isNull();
        assertThat(priced.steps()).extracting(CalculationStep::substitution)
                .containsExactly("1.750 ÷ 1.000 × 150 = 262,50", "210.875 ÷ 1.000 × 150 = 31.631,25");
    }

    @Test
    void withoutPrice_noCostAndNoSteps() {
        assertThat(ProductPrice.of(null, null)).isNull();
        CorrectionCosts.Priced priced = CorrectionCosts.lime(null, d("80"), d("5.62"), d("67.72"));

        assertThat(priced.cost()).isNull();
        assertThat(priced.steps()).isEmpty();
    }

    @Test
    void invalidPrices_areRefused() {
        assertThatThrownBy(() -> ProductPrice.of(null, d("20")))
                .isInstanceOf(AgroCalculationBusinessException.class).hasMessageContaining("preço");
        assertThatThrownBy(() -> ProductPrice.of(d("0"), null))
                .isInstanceOf(AgroCalculationBusinessException.class);
        assertThatThrownBy(() -> ProductPrice.of(d("180"), d("-1")))
                .isInstanceOf(AgroCalculationBusinessException.class);
    }
}
