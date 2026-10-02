package com.safralogic.backend.modules.agrocalculator.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationBalanceClass;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationStep;
import com.safralogic.backend.modules.agrocalculator.domain.model.CationBalance;
import com.safralogic.backend.modules.agrocalculator.domain.model.CationBalanceIndicator;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

/**
 * Oráculo: exercício resolvido em LOPES & GUILHERME, Interpretação de análise
 * de solo: conceitos e aplicações (Boletim Técnico 2, ANDA, ed. rev. 2004),
 * item "Percentagem de saturação de cátions da CTC a pH 7,0".
 *
 * Amostra do manual: Ca 0,4; Mg 0,1; K 0,05; Al 1,5; H 3,7 (H+Al 5,2)
 * cmolc/dm3 -> T = 5,75. O manual imprime "6,9% de Ca, 1,7% de Mg e 0,9% de K"
 * e "relação Ca:Mg de 4:1". O 6,9 do Ca é truncamento do próprio manual
 * (100 x 0,4 / 5,75 = 6,956...); o K (0,8695... -> 0,9) e o V% (9,565... ->
 * 9,6) do mesmo exercício são arredondados, então o calculador arredonda.
 */
class CationBalanceCalculatorTest {

    private final CationBalanceCalculator calculator = new CationBalanceCalculator();

    private static SoilSample manualSample() {
        return new SoilSample(
                new BigDecimal("0.4"),   // Ca
                new BigDecimal("0.1"),   // Mg
                new BigDecimal("0.05"),  // K
                null,                    // Na
                new BigDecimal("1.5"),   // Al
                new BigDecimal("5.2"),   // H+Al
                CationUnit.CMOLC_DM3);
    }

    @Test
    void calculate_manualSample_retornaParticipacoesNaCtcDoManual() {
        CationBalance balance = calculator.calculate(manualSample());

        assertThat(balance.calciumSaturation().value()).isEqualByComparingTo("7.0");
        assertThat(balance.magnesiumSaturation().value()).isEqualByComparingTo("1.7");
        assertThat(balance.potassiumSaturation().value()).isEqualByComparingTo("0.9");
    }

    @Test
    void calculate_manualSample_retornaRelacoesEntreCations() {
        CationBalance balance = calculator.calculate(manualSample());

        assertThat(balance.calciumMagnesiumRatio().value()).isEqualByComparingTo("4.0");
        assertThat(balance.calciumPotassiumRatio().value()).isEqualByComparingTo("8.0");
        assertThat(balance.magnesiumPotassiumRatio().value()).isEqualByComparingTo("2.0");
        assertThat(balance.calciumPlusMagnesiumPotassiumRatio().value()).isEqualByComparingTo("10.0");
    }

    /** O manual conclui "grande desbalanço": só a relação Ca/Mg (4:1) está adequada. */
    @Test
    void calculate_manualSample_classificaSoCaMgComoAdequada() {
        CationBalance balance = calculator.calculate(manualSample());

        assertThat(balance.calciumMagnesiumRatio().interpretation()).isEqualTo(CationBalanceClass.ADEQUATE);
        assertThat(balance.calciumPotassiumRatio().interpretation()).isEqualTo(CationBalanceClass.BELOW_RANGE);
        assertThat(balance.magnesiumPotassiumRatio().interpretation()).isEqualTo(CationBalanceClass.BELOW_RANGE);
        assertThat(balance.calciumPlusMagnesiumPotassiumRatio().interpretation())
                .isEqualTo(CationBalanceClass.BELOW_RANGE);
        assertThat(balance.calciumSaturation().interpretation()).isEqualTo(CationBalanceClass.BELOW_RANGE);
        assertThat(balance.magnesiumSaturation().interpretation()).isEqualTo(CationBalanceClass.BELOW_RANGE);
        assertThat(balance.potassiumSaturation().interpretation()).isEqualTo(CationBalanceClass.BELOW_RANGE);
    }

    @Test
    void calculate_anySample_devolveFaixaAdequadaUsadaEmCadaIndicador() {
        CationBalance balance = calculator.calculate(manualSample());

        assertRange(balance.calciumMagnesiumRatio(), "2", "10");
        assertRange(balance.calciumPotassiumRatio(), "15", "25");
        assertRange(balance.magnesiumPotassiumRatio(), "5", "15");
        assertRange(balance.calciumPlusMagnesiumPotassiumRatio(), "20", "30");
        assertRange(balance.calciumSaturation(), "60", "70");
        assertRange(balance.magnesiumSaturation(), "10", "20");
        assertRange(balance.potassiumSaturation(), "2", "5");
    }

    @Test
    void calculate_balancedSample_classificaTudoComoAdequado() {
        // Ca 6,5 / Mg 1,5 / K 0,3 em T = 10 -> 65%, 15%, 3%; Ca/Mg 4,3; Ca/K 21,7; Mg/K 5,0; (Ca+Mg)/K 26,7
        SoilSample balanced = new SoilSample(
                new BigDecimal("6.5"), new BigDecimal("1.5"), new BigDecimal("0.3"),
                null, null, new BigDecimal("1.7"), CationUnit.CMOLC_DM3);

        CationBalance balance = calculator.calculate(balanced);

        assertThat(balance.calciumSaturation().value()).isEqualByComparingTo("65.0");
        assertThat(balance.magnesiumPotassiumRatio().value()).isEqualByComparingTo("5.0");
        assertThat(balance.calciumMagnesiumRatio().interpretation()).isEqualTo(CationBalanceClass.ADEQUATE);
        assertThat(balance.calciumPotassiumRatio().interpretation()).isEqualTo(CationBalanceClass.ADEQUATE);
        assertThat(balance.magnesiumPotassiumRatio().interpretation()).isEqualTo(CationBalanceClass.ADEQUATE);
        assertThat(balance.calciumPlusMagnesiumPotassiumRatio().interpretation())
                .isEqualTo(CationBalanceClass.ADEQUATE);
        assertThat(balance.calciumSaturation().interpretation()).isEqualTo(CationBalanceClass.ADEQUATE);
        assertThat(balance.magnesiumSaturation().interpretation()).isEqualTo(CationBalanceClass.ADEQUATE);
        assertThat(balance.potassiumSaturation().interpretation()).isEqualTo(CationBalanceClass.ADEQUATE);
    }

    @Test
    void calculate_excessCalcium_classificaAcimaDaFaixa() {
        // Ca 9 / Mg 0,5 / K 0,1 em T = 10 -> Ca 90%, Ca/Mg 18, Ca/K 90
        SoilSample calcitic = new SoilSample(
                new BigDecimal("9.0"), new BigDecimal("0.5"), new BigDecimal("0.1"),
                null, null, new BigDecimal("0.4"), CationUnit.CMOLC_DM3);

        CationBalance balance = calculator.calculate(calcitic);

        assertThat(balance.calciumSaturation().interpretation()).isEqualTo(CationBalanceClass.ABOVE_RANGE);
        assertThat(balance.calciumMagnesiumRatio().interpretation()).isEqualTo(CationBalanceClass.ABOVE_RANGE);
        assertThat(balance.calciumPotassiumRatio().interpretation()).isEqualTo(CationBalanceClass.ABOVE_RANGE);
    }

    @Test
    void calculate_zeroPotassium_devolveRelacoesComPotassioNulasComMotivo() {
        SoilSample withoutPotassium = new SoilSample(
                new BigDecimal("2.0"), new BigDecimal("0.8"), BigDecimal.ZERO,
                null, null, new BigDecimal("4.0"), CationUnit.CMOLC_DM3);

        CationBalance balance = calculator.calculate(withoutPotassium);

        assertUndefined(balance.calciumPotassiumRatio(), "potássio");
        assertUndefined(balance.magnesiumPotassiumRatio(), "potássio");
        assertUndefined(balance.calciumPlusMagnesiumPotassiumRatio(), "potássio");
        assertThat(balance.calciumMagnesiumRatio().value()).isEqualByComparingTo("2.5");
        assertThat(balance.potassiumSaturation().value()).isEqualByComparingTo("0.0");
        assertThat(balance.potassiumSaturation().interpretation()).isEqualTo(CationBalanceClass.BELOW_RANGE);
    }

    @Test
    void calculate_zeroMagnesium_devolveCaMgNulaMasCalculaAsDemais() {
        SoilSample withoutMagnesium = new SoilSample(
                new BigDecimal("2.0"), BigDecimal.ZERO, new BigDecimal("0.2"),
                null, null, new BigDecimal("4.0"), CationUnit.CMOLC_DM3);

        CationBalance balance = calculator.calculate(withoutMagnesium);

        assertUndefined(balance.calciumMagnesiumRatio(), "magnésio");
        assertThat(balance.calciumPotassiumRatio().value()).isEqualByComparingTo("10.0");
        assertThat(balance.magnesiumPotassiumRatio().value()).isEqualByComparingTo("0.0");
        assertThat(balance.calciumPlusMagnesiumPotassiumRatio().value()).isEqualByComparingTo("10.0");
    }

    @Test
    void calculate_mmolcSample_convergeParaMesmoResultado() {
        SoilSample inMmolc = new SoilSample(
                new BigDecimal("4"), new BigDecimal("1"), new BigDecimal("0.5"),
                null, new BigDecimal("15"), new BigDecimal("52"), CationUnit.MMOLC_DM3);

        CationBalance fromMmolc = calculator.calculate(inMmolc);
        CationBalance fromCmolc = calculator.calculate(manualSample());

        assertThat(fromMmolc.calciumSaturation().value()).isEqualByComparingTo(fromCmolc.calciumSaturation().value());
        assertThat(fromMmolc.calciumMagnesiumRatio().value())
                .isEqualByComparingTo(fromCmolc.calciumMagnesiumRatio().value());
        assertThat(fromMmolc.calciumPlusMagnesiumPotassiumRatio().value())
                .isEqualByComparingTo(fromCmolc.calciumPlusMagnesiumPotassiumRatio().value());
    }

    @Test
    void calculate_anySample_carregaMetodoComFonteDoBoletimAnda() {
        CationBalance balance = calculator.calculate(manualSample());

        assertThat(balance.method()).isEqualTo(AgronomicMethod.CATION_BALANCE);
        assertThat(balance.method().getSource()).contains("LOPES").contains("ANDA");
    }

    @Test
    void calculate_zeroTotalCec_lancaBusinessException() {
        SoilSample emptySample = new SoilSample(
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                null, null, BigDecimal.ZERO, CationUnit.CMOLC_DM3);

        assertThatThrownBy(() -> calculator.calculate(emptySample))
                .isInstanceOf(AgroCalculationBusinessException.class)
                .extracting("agroCalculationErrorCode")
                .isEqualTo(AgroCalculationErrorCode.AGRO_CALCULATION_ZERO_TOTAL_CEC);
    }

    private static void assertRange(CationBalanceIndicator indicator, String lower, String upper) {
        assertThat(indicator.adequateLowerBound()).isEqualByComparingTo(lower);
        assertThat(indicator.adequateUpperBound()).isEqualByComparingTo(upper);
    }

    private static void assertUndefined(CationBalanceIndicator indicator, String zeroCation) {
        assertThat(indicator.value()).isNull();
        assertThat(indicator.interpretation()).isNull();
        assertThat(indicator.reason()).containsIgnoringCase(zeroCation).containsIgnoringCase("zero");
        assertThat(indicator.adequateLowerBound()).isNotNull();
    }

    /*
     * Fita do balanço sobre o exercício do próprio Boletim Técnico 2 (T = 5,75):
     * relações exatas (0,4/0,1 = 4) e participações com o exato antes do
     * arredondamento (100 × 0,4 / 5,75 = 6,9565… → 7,0).
     */
    @Test
    void calculate_passoAPasso_exercicioDoBoletim() {
        CationBalance balance = calculator.calculate(manualSample());

        assertThat(balance.steps()).extracting(CalculationStep::label).containsExactly(
                "Soma de bases (SB)", "CTC a pH 7,0 (T)", "Relação Ca/Mg", "Relação Ca/K", "Relação Mg/K",
                "Relação (Ca+Mg)/K", "Participação do Ca na CTC", "Participação do Mg na CTC",
                "Participação do K na CTC");
        assertThat(balance.steps()).extracting(CalculationStep::substitution).containsExactly(
                "0,4 + 0,1 + 0,05 = 0,55",
                "0,55 + 5,2 = 5,75",
                "0,4 / 0,1 = 4,0",
                "0,4 / 0,05 = 8,0",
                "0,1 / 0,05 = 2,0",
                "(0,4 + 0,1) / 0,05 = 10,0",
                "100 × 0,4 / 5,75 = 6,9565 → 7,0",
                "100 × 0,1 / 5,75 = 1,7391 → 1,7",
                "100 × 0,05 / 5,75 = 0,8696 → 0,9");
        assertThat(balance.steps().get(2).reference()).isEqualTo("ANDA, Boletim Técnico 2 (2004), Tabela 5A");
        assertThat(balance.steps().get(6).reference())
                .isEqualTo("ANDA, Boletim Técnico 2 (2004), balanço teórico ideal");
    }

    @Test
    void calculate_passoAPasso_potassioZero_explicaARelacaoIndefinida() {
        SoilSample withoutPotassium = new SoilSample(new BigDecimal("2.5"), new BigDecimal("1.2"),
                BigDecimal.ZERO, null, null, new BigDecimal("6.0"), CationUnit.CMOLC_DM3);

        CalculationStep caK = calculator.calculate(withoutPotassium).steps().get(3);

        assertThat(caK.substitution()).isEqualTo("K = 0: relação Ca/K indefinida");
        assertThat(caK.result()).isNull();
    }

    /*
     * O Boletim Técnico 2 traz duas faixas para a participação do K na CTC: o
     * balanço teórico ideal (2-5%) e a Tabela 5A do Cerrado (Adequado 2 a 3; Alto
     * > 3). K 0,4 em T 10 = 4%: adequado por uma, acima pela outra — a tela mostra
     * as duas, cada uma com a sua fonte.
     */
    @Test
    void calculate_participacaoDoK_classificaPelasDuasReferenciasDoBoletim() {
        SoilSample sample = new SoilSample(new BigDecimal("2.5"), new BigDecimal("1.2"),
                new BigDecimal("0.4"), null, null, new BigDecimal("5.9"), CationUnit.CMOLC_DM3);

        CationBalance balance = calculator.calculate(sample);

        assertThat(balance.potassiumSaturation().value()).isEqualByComparingTo("4.0");
        assertThat(balance.potassiumSaturation().interpretation()).isEqualTo(CationBalanceClass.ADEQUATE);
        assertThat(balance.potassiumSaturation().reference())
                .isEqualTo("ANDA, Boletim Técnico 2 (2004), balanço teórico ideal");
        assertThat(balance.potassiumSaturationCerrado().value()).isEqualByComparingTo("4.0");
        assertThat(balance.potassiumSaturationCerrado().interpretation()).isEqualTo(CationBalanceClass.ABOVE_RANGE);
        assertThat(balance.potassiumSaturationCerrado().adequateUpperBound()).isEqualByComparingTo("3");
        assertThat(balance.potassiumSaturationCerrado().reference())
                .isEqualTo("ANDA, Boletim Técnico 2 (2004), Tabela 5A");
    }
}
