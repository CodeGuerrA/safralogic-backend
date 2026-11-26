package com.safralogic.backend.modules.agrocalculator.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.dto.AluminumCalciumMagnesiumLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.BufferCapacitySource;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.LimingCrop;
import com.safralogic.backend.modules.agrocalculator.domain.exception.AgroCalculationInputException;
import com.safralogic.backend.modules.agrocalculator.domain.model.AluminumCalciumMagnesiumLiming;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

/**
 * Calagem pela neutralização do Al3+ e elevação de Ca2+ + Mg2+ (CALC-03):
 * NC = CA + CD, CA = Y [Al − (mt × t / 100)], CD = X − (Ca + Mg), cada uma zero
 * quando negativa (ALVAREZ V. & RIBEIRO, 5ª Aproximação, CFSEMG 1999, cap. 8).
 *
 * Oráculos publicados, nunca a própria implementação:
 * - Exemplo resolvido do manual (p. 51), cafeeiro (mt 25, X 3,5 do Quadro 8.1):
 *   argila 60%, P-rem 9,4 mg/L, Al 0,8, Ca 0,1, Mg 0,1, SB 0,21, t 1,01, T 8,01 →
 *   pela argila Y 3 e NC 4,94 t/ha; pelo P-rem Y 2,96 e NC 4,92 t/ha.
 * - Solo 8 de URREA RAMÍREZ (UFV, Quadro 17): Al 0, Ca+Mg 1,79, X 2 → NC 0,21 t/ha.
 */
class AluminumCalciumMagnesiumLimingCalculatorTest {

    private final AluminumCalciumMagnesiumLimingCalculator calculator = new AluminumCalciumMagnesiumLimingCalculator();

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    /** O solo do exemplo do manual: K 0,01 fecha SB 0,21, t 1,01 e T 8,01. */
    private static SoilSample manualSample() {
        return new SoilSample(d("0.1"), d("0.1"), d("0.01"), null, d("0.8"), d("7.8"), CationUnit.CMOLC_DM3);
    }

    private static AluminumCalciumMagnesiumLimingDomainRequest coffee(BigDecimal clay, BigDecimal remainingP,
            BigDecimal prnt, LimeApplication application) {
        return new AluminumCalciumMagnesiumLimingDomainRequest(manualSample(), clay, remainingP, d("25"), d("3.5"),
                prnt, null, application, null);
    }

    @Test
    void manualExample_byClay_matchesThePrintedRequirement() {
        AluminumCalciumMagnesiumLiming result = calculator.calculate(coffee(d("60"), null, d("100"), null));

        // 3 [0,8 − (25 × 1,01/100)] + 3,5 − 0,2 = 1,64 + 3,3 = 4,94 t/ha
        assertThat(result.bufferCapacity()).isEqualByComparingTo("3.00");
        assertThat(result.bufferCapacitySource()).isEqualTo(BufferCapacitySource.CLAY);
        assertThat(result.effectiveCec()).isEqualByComparingTo("1.01");
        assertThat(result.acidityCorrectionTons()).isEqualByComparingTo("1.64");
        assertThat(result.deficiencyCorrectionTons()).isEqualByComparingTo("3.30");
        assertThat(result.requirementTons()).isEqualByComparingTo("4.94");
        assertThat(result.method()).isEqualTo(AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM);
    }

    @Test
    void manualExample_byRemainingPhosphorus_matchesThePrintedRequirement() {
        AluminumCalciumMagnesiumLiming result = calculator.calculate(coffee(null, d("9.4"), d("100"), null));

        // Y 2,96 [0,8 − 0,2525] + 3,3 = 1,62 + 3,3 = 4,92 t/ha
        assertThat(result.bufferCapacity()).isEqualByComparingTo("2.96");
        assertThat(result.bufferCapacitySource()).isEqualTo(BufferCapacitySource.REMAINING_PHOSPHORUS);
        assertThat(result.acidityCorrectionTons()).isEqualByComparingTo("1.62");
        assertThat(result.requirementTons()).isEqualByComparingTo("4.92");
    }

    @Test
    void remainingPhosphorus_takesPrecedenceOverClay() {
        AluminumCalciumMagnesiumLiming result = calculator.calculate(coffee(d("60"), d("9.4"), d("100"), null));

        assertThat(result.bufferCapacitySource()).isEqualTo(BufferCapacitySource.REMAINING_PHOSPHORUS);
        assertThat(result.requirementTons()).isEqualByComparingTo("4.92");
    }

    @Test
    void quantityToApply_correctsByPrntDepthAndSurface() {
        AluminumCalciumMagnesiumLiming result = calculator.calculate(
                coffee(null, d("9.4"), d("90"), LimeApplication.of(d("5"), d("80"))));

        // 4,9206 × 100/90 × 80/100 × 5/20 = 1,09346… → 1,09 t/ha
        assertThat(result.referenceDosePerHectareTons()).isEqualByComparingTo("5.47");
        assertThat(result.dosePerHectareTons()).isEqualByComparingTo("1.09");
    }

    @Test
    void aluminumBelowTheTolerance_doesNotDiscountCalciumMagnesium() {
        // Solo 8 (UFV): Al 0, Ca 1,23 + Mg 0,56 = 1,79, X 2, mt 15, P-rem 50
        SoilSample soil8 = new SoilSample(d("1.23"), d("0.56"), d("0.11"), null, d("0"), d("0.5"),
                CationUnit.CMOLC_DM3);

        AluminumCalciumMagnesiumLiming result = calculator.calculate(new AluminumCalciumMagnesiumLimingDomainRequest(
                soil8, null, d("50"), d("15"), d("2"), d("100"), null, null, null));

        assertThat(result.acidityCorrectionTons()).isEqualByComparingTo("0");
        assertThat(result.deficiencyCorrectionTons()).isEqualByComparingTo("0.21");
        assertThat(result.requirementTons()).isEqualByComparingTo("0.21");
    }

    @Test
    void calciumMagnesiumAboveX_doesNotDiscountTheAcidityCorrection() {
        // Ca+Mg 4,0 > X 3,5: só a CA conta. Argila 35% → Y 2,0 (limite de faixa); mt 0 → CA = 2,0 × 0,8
        SoilSample sample = new SoilSample(d("3.0"), d("1.0"), d("0.2"), null, d("0.8"), d("4.0"),
                CationUnit.CMOLC_DM3);

        AluminumCalciumMagnesiumLiming result = calculator.calculate(new AluminumCalciumMagnesiumLimingDomainRequest(
                sample, d("35"), null, d("0"), d("3.5"), d("100"), null, null, null));

        assertThat(result.deficiencyCorrectionTons()).isEqualByComparingTo("0");
        assertThat(result.requirementTons()).isEqualByComparingTo("1.60");
    }

    /* Dentro da faixa, interpolação linear: argila 25% está entre 15 (Y 1,0) e 35 (Y 2,0). */
    @Test
    void bufferCapacity_isInterpolatedInsideTheBand() {
        AluminumCalciumMagnesiumLiming result = calculator.calculate(coffee(d("25"), null, d("100"), null));

        assertThat(result.bufferCapacity()).isEqualByComparingTo("1.50");
    }

    /* Sem mt, a forma simplificada: Y × Al + [X − (Ca + Mg)]. */
    @Test
    void withoutMaxAluminumSaturation_theWholeAluminumIsNeutralized() {
        AluminumCalciumMagnesiumLiming result = calculator.calculate(new AluminumCalciumMagnesiumLimingDomainRequest(
                manualSample(), d("60"), null, null, d("3.5"), d("100"), null, null, null));

        // 3 × 0,8 + 3,3 = 5,70
        assertThat(result.requirementTons()).isEqualByComparingTo("5.70");
    }

    @Test
    void withoutCropAndMaxAluminumSaturation_theStepsSayThatMtZeroWasAssumed() {
        AluminumCalciumMagnesiumLiming result = calculator.calculate(new AluminumCalciumMagnesiumLimingDomainRequest(
                manualSample(), d("60"), null, null, d("3.5"), d("100"), null, null, null));

        assertThat(result.requirementTons()).isEqualByComparingTo("5.70");
        assertThat(result.steps()).filteredOn(step -> step.label().equals("Saturação por Al tolerada (mt)"))
                .singleElement()
                .satisfies(step -> assertThat(step.substitution())
                        .contains("mt = 0").contains("sem cultura").contains("todo o Al"));
    }

    @Test
    void withMaxAluminumSaturationInformed_noAssumptionStepIsAdded() {
        AluminumCalciumMagnesiumLiming result = calculator.calculate(coffee(d("60"), null, d("100"), null));

        assertThat(result.steps()).extracting(step -> step.label()).doesNotContain("Saturação por Al tolerada (mt)");
    }

    @Test
    void sampleWithoutSeparateAluminum_isRefused() {
        SoilSample withoutAluminum = new SoilSample(d("0.1"), d("0.1"), d("0.01"), null, null, d("7.8"),
                CationUnit.CMOLC_DM3);

        assertThatThrownBy(() -> calculator.calculate(new AluminumCalciumMagnesiumLimingDomainRequest(
                withoutAluminum, d("60"), null, d("25"), d("3.5"), d("100"), null, null, null)))
                .isInstanceOf(AgroCalculationInputException.class)
                .hasMessageContaining("alumínio");
    }

    @Test
    void withoutClayAndRemainingPhosphorus_isRefused() {
        assertThatThrownBy(() -> calculator.calculate(coffee(null, null, d("100"), null)))
                .isInstanceOf(AgroCalculationInputException.class);
    }

    @Test
    void valuesOutsideTheTables_areRefused() {
        assertThatThrownBy(() -> calculator.calculate(coffee(null, d("61"), d("100"), null)))
                .isInstanceOf(AgroCalculationInputException.class);
        assertThatThrownBy(() -> calculator.calculate(coffee(d("101"), null, d("100"), null)))
                .isInstanceOf(AgroCalculationInputException.class);
        assertThatThrownBy(() -> calculator.calculate(new AluminumCalciumMagnesiumLimingDomainRequest(
                manualSample(), d("60"), null, d("101"), d("3.5"), d("100"), null, null, null)))
                .isInstanceOf(AgroCalculationInputException.class);
        assertThatThrownBy(() -> calculator.calculate(new AluminumCalciumMagnesiumLimingDomainRequest(
                manualSample(), d("60"), null, d("25"), d("0"), d("100"), null, null, null)))
                .isInstanceOf(AgroCalculationInputException.class);
        assertThatThrownBy(() -> calculator.calculate(coffee(d("60"), null, d("0"), null)))
                .isInstanceOf(AgroCalculationInputException.class);
    }

    @Test
    void theTapeShowsEveryStepOfTheSum() {
        AluminumCalciumMagnesiumLiming result = calculator.calculate(coffee(null, d("9.4"), d("100"), null));

        assertThat(result.steps()).extracting("label").contains(
                "Capacidade-tampão da acidez (Y)", "CTC efetiva (t)",
                "Correção da acidez (CA)", "Correção da deficiência de Ca e Mg (CD)",
                "Necessidade de calagem (NC)");
    }

    /* Cultura do Quadro 8.1 preenche mt e X não informados: café mt 25, X 3,5 — o mesmo resultado do exemplo. */
    @Test
    void crop_fillsMtAndXFromTheManualTable() {
        AluminumCalciumMagnesiumLiming result = calculator.calculate(new AluminumCalciumMagnesiumLimingDomainRequest(
                manualSample(), d("60"), null, null, null, d("100"), null, null, LimingCrop.COFFEE));

        assertThat(result.requirementTons()).isEqualByComparingTo("4.94");
        assertThat(result.crop()).isEqualTo(LimingCrop.COFFEE);
    }

    /* Mandioca: "Não utilizar mais de 2 t/ha de calcário por aplicação" (Quadro 8.1). */
    @Test
    void doseAboveTheCropLimit_warnsToSplit() {
        AluminumCalciumMagnesiumLiming result = calculator.calculate(new AluminumCalciumMagnesiumLimingDomainRequest(
                manualSample(), d("60"), null, d("25"), d("3.5"), d("100"), null, null, LimingCrop.CASSAVA));

        assertThat(result.cropWarnings()).anySatisfy(w -> assertThat(w).contains("2 t/ha").contains("parcele"));
    }
}
