package com.safralogic.backend.modules.agrocalculator.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationStep;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.SmpLiming;

/**
 * Solos com baixo poder tampão (CALC-08). Manual RS/SC 2016, item 5.2.1, p. 72: em solos
 * "arenosos e/ou pobres em matéria orgânica, geralmente com Índice SMP maior que 6,3", o SMP
 * pode subestimar a dose, e o manual recomenda (t/ha, PRNT 100%, 0-20 cm; MO em %, Al em
 * cmolc/dm3):
 * NC pH 5,5 = -0,653 + 0,480 MO + 1,937 Al;
 * NC pH 6,0 = -0,516 + 0,805 MO + 2,435 Al;
 * NC pH 6,5 = -0,122 + 1,193 MO + 2,713 Al.
 * Os ajustes de PRNT e de aplicação são "os mesmos fatores empregados para o SMP".
 *
 * O manual não traz exemplo resolvido: os oráculos são as equações com as contas à mão.
 */
class SmpLowBufferLimingTest {

    private final SmpLimingCalculator calculator = new SmpLimingCalculator();

    private static BigDecimal d(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    private static SmpLimingDomainRequest request(String smp, TargetPh target, String prnt, String organicMatter,
            String aluminum, CationUnit aluminumUnit, LimeApplication application) {
        return new SmpLimingDomainRequest(d(smp), target, d(prnt), null, application, d(organicMatter),
                d(aluminum), aluminumUnit);
    }

    private static SmpLimingDomainRequest sandySoil(String organicMatter, String aluminum) {
        return request("6.5", TargetPh.PH_6_0, "100", organicMatter, aluminum, CationUnit.CMOLC_DM3, null);
    }

    /* pH 6,0: -0,516 + 0,805 × 1,5 + 2,435 × 0,4 = -0,516 + 1,2075 + 0,974 = 1,6655 → 1,67 t/ha. */
    @Test
    void equationAtPh60_fromTheManualCoefficients() {
        SmpLiming result = calculator.calculate(sandySoil("1.5", "0.4"));

        assertThat(result.lowBuffer()).isNotNull();
        assertThat(result.lowBuffer().requirementTons()).isEqualByComparingTo("1.67");
        assertThat(result.lowBuffer().dosePerHectareTons()).isEqualByComparingTo("1.67");
        // A tabela continua saindo ao lado: SMP 6,5 e pH 6,0 → 1,1 t/ha.
        assertThat(result.dosePerHectareTons()).isEqualByComparingTo("1.10");
    }

    /* pH 5,5: -0,653 + 0,480 × 2 + 1,937 × 0,5 = -0,653 + 0,96 + 0,9685 = 1,2755 → 1,28 t/ha. */
    @Test
    void equationAtPh55() {
        SmpLiming result = calculator.calculate(
                request("6.6", TargetPh.PH_5_5, "100", "2", "0.5", CationUnit.CMOLC_DM3, null));

        assertThat(result.lowBuffer().requirementTons()).isEqualByComparingTo("1.28");
    }

    /* pH 6,5: -0,122 + 1,193 × 2 + 2,713 × 0,5 = -0,122 + 2,386 + 1,3565 = 3,6205 → 3,62 t/ha. */
    @Test
    void equationAtPh65() {
        SmpLiming result = calculator.calculate(
                request("6.6", TargetPh.PH_6_5, "100", "2", "0.5", CationUnit.CMOLC_DM3, null));

        assertThat(result.lowBuffer().requirementTons()).isEqualByComparingTo("3.62");
    }

    /* pH 5,5 sem Al e com pouca MO: -0,653 + 0,480 × 0,5 = -0,413 — calcário negativo não existe: zero. */
    @Test
    void negativeRequirement_isZero() {
        SmpLiming result = calculator.calculate(
                request("6.8", TargetPh.PH_5_5, "100", "0.5", "0", CationUnit.CMOLC_DM3, null));

        assertThat(result.lowBuffer().requirementTons()).isEqualByComparingTo("0");
        assertThat(result.lowBuffer().dosePerHectareTons()).isEqualByComparingTo("0");
    }

    /* PRNT 80: 1,6655 × 100 / 80 = 2,081875 → 2,08 t/ha. */
    @Test
    void prnt_correctsTheEquationDose() {
        SmpLiming result = calculator.calculate(
                request("6.5", TargetPh.PH_6_0, "80", "1.5", "0.4", CationUnit.CMOLC_DM3, null));

        assertThat(result.lowBuffer().requirementTons()).isEqualByComparingTo("1.67");
        assertThat(result.lowBuffer().referenceDosePerHectareTons()).isEqualByComparingTo("2.08");
        assertThat(result.lowBuffer().dosePerHectareTons()).isEqualByComparingTo("2.08");
    }

    /* Mesmos fatores do SMP: 10 cm → × 10/20; 1,6655 × 0,5 = 0,83275 → 0,83 t/ha. */
    @Test
    void application_adjustsTheEquationDoseLikeTheTable() {
        SmpLiming result = calculator.calculate(request("6.5", TargetPh.PH_6_0, "100", "1.5", "0.4",
                CationUnit.CMOLC_DM3, LimeApplication.of(d("10"), d("100"))));

        assertThat(result.lowBuffer().dosePerHectareTons()).isEqualByComparingTo("0.83");
    }

    /* Laudo em mmolc/dm3: 4 mmolc = 0,4 cmolc, a unidade das equações. */
    @Test
    void aluminumInMillimoles_isConverted() {
        SmpLiming result = calculator.calculate(
                request("6.5", TargetPh.PH_6_0, "100", "1.5", "4", CationUnit.MMOLC_DM3, null));

        assertThat(result.lowBuffer().requirementTons()).isEqualByComparingTo("1.67");
        assertThat(result.lowBuffer().aluminumCmolc()).isEqualByComparingTo("0.4");
    }

    /* O manual liga as equações aos solos pouco tamponados, que ele identifica pelo SMP acima de 6,3. */
    @Test
    void smpUpTo63_doesNotUseTheEquation() {
        SmpLiming result = calculator.calculate(
                request("6.3", TargetPh.PH_6_0, "100", "1.5", "0.4", CationUnit.CMOLC_DM3, null));

        assertThat(result.lowBuffer()).isNull();
    }

    @Test
    void withoutOrganicMatterOrAluminum_onlyTheTableAndTheWarning() {
        SmpLiming withoutAluminum = calculator.calculate(sandySoil("1.5", null));
        SmpLiming withoutOrganicMatter = calculator.calculate(sandySoil(null, "0.4"));

        assertThat(withoutAluminum.lowBuffer()).isNull();
        assertThat(withoutOrganicMatter.lowBuffer()).isNull();
        assertThat(withoutAluminum.lowBufferWarning()).contains("6,3");
    }

    @Test
    void negativeOrganicMatterOrAluminum_isRefused() {
        assertThatThrownBy(() -> calculator.calculate(sandySoil("-1", "0.4")))
                .isInstanceOf(AgroCalculationBusinessException.class);
        assertThatThrownBy(() -> calculator.calculate(sandySoil("1.5", "-0.1")))
                .isInstanceOf(AgroCalculationBusinessException.class);
    }

    /* A fita mostra a equação com os números, depois o PRNT e a aplicação, como na tabela. */
    @Test
    void tape_showsTheEquationSteps() {
        SmpLiming result = calculator.calculate(sandySoil("1.5", "0.4"));

        assertThat(result.steps()).extracting(CalculationStep::label)
                .contains("NC pela MO e pelo Al, em solo pouco tamponado", "Dose pela MO e pelo Al para o PRNT");
        CalculationStep equation = result.steps().stream()
                .filter(step -> step.label().equals("NC pela MO e pelo Al, em solo pouco tamponado"))
                .findFirst().orElseThrow();
        assertThat(equation.formula()).isEqualTo("NC = -0,516 + 0,805 × MO + 2,435 × Al (pH 6,0)");
        assertThat(equation.substitution()).isEqualTo("-0,516 + 0,805 × 1,5 + 2,435 × 0,4 = 1,6655 → 1,67");
        assertThat(equation.reference()).isEqualTo("Manual RS/SC, 2016, item 5.2.1");
        // O operando é a NC exata, a mesma da conta: "1,67 × 1 = 1,6655" não fecharia.
        assertThat(result.steps()).filteredOn(step -> step.label().equals("Dose pela MO e pelo Al para o PRNT"))
                .singleElement().extracting(CalculationStep::substitution)
                .isEqualTo("1,6655 × 1 = 1,6655 → 1,67");
    }
}
