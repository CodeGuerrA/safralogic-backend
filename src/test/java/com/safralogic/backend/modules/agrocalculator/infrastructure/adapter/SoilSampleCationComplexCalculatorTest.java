package com.safralogic.backend.modules.agrocalculator.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.soilanalysis.domain.model.CationComplex;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerContents;

/**
 * O módulo de laudos pede as fórmulas pela porta dele; aqui se prova que a calculadora as entrega
 * iguais às do SoilSample. Oráculo: exercício resolvido de LOPES & GUILHERME, Interpretação de
 * análise de solo (ANDA, Boletim Técnico 2, ed. rev. 2004): Ca 0,4, Mg 0,1, K 0,05, Al 1,5,
 * H+Al 5,2 dão SB 0,55, T 5,75, V 9,6% e m 73,2%.
 */
class SoilSampleCationComplexCalculatorTest {

    private final SoilSampleCationComplexCalculator calculator = new SoilSampleCationComplexCalculator();

    private static BigDecimal d(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    private static LayerContents contents(String ca, String mg, String k, String na, String al, String hAl) {
        return new LayerContents(d(ca), d(mg), d(k), d(na), d(al), d(hAl));
    }

    @Test
    void manualExample_givesTheIndicesTheManualPrints() {
        CationComplex complex = calculator.calculate(contents("0.4", "0.1", "0.05", null, "1.5", "5.2")).orElseThrow();

        assertThat(complex.sumOfBases()).isEqualByComparingTo("0.55");
        assertThat(complex.totalCec()).isEqualByComparingTo("5.75");
        assertThat(complex.effectiveCec()).isEqualByComparingTo("2.05");
        assertThat(complex.baseSaturation()).isCloseTo(new BigDecimal("9.565"), org.assertj.core.data.Offset.offset(new BigDecimal("0.01")));
        assertThat(complex.aluminumSaturation()).isCloseTo(new BigDecimal("73.17"), org.assertj.core.data.Offset.offset(new BigDecimal("0.01")));
    }

    @Test
    void missingRequiredContent_isNotRecalculable() {
        assertThat(calculator.calculate(contents(null, "0.1", "0.05", null, "1.5", "5.2"))).isEmpty();
        assertThat(calculator.calculate(contents("0.4", "0.1", "0.05", null, "1.5", null))).isEmpty();
    }

    @Test
    void negativeContent_isNotRecalculable_insteadOfBreakingTheLayer() {
        assertThat(calculator.calculate(contents("-0.4", "0.1", "0.05", null, "1.5", "5.2"))).isEmpty();
    }

    @Test
    void withoutAluminum_hasNoEffectiveCecNorAluminumSaturation() {
        CationComplex complex = calculator.calculate(contents("2", "1", "0.2", null, null, "3")).orElseThrow();

        assertThat(complex.effectiveCec()).isNull();
        assertThat(complex.aluminumSaturation()).isNull();
        assertThat(complex.baseSaturation()).isNotNull();
    }

    @Test
    void zeroTotalCec_hasNoBaseSaturation() {
        CationComplex complex = calculator.calculate(contents("0", "0", "0", null, null, "0")).orElseThrow();

        assertThat(complex.totalCec()).isEqualByComparingTo("0");
        assertThat(complex.baseSaturation()).isNull();
    }
}
