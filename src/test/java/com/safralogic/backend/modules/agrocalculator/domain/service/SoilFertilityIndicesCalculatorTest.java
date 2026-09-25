package com.safralogic.backend.modules.agrocalculator.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AluminumSaturationClass;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SodiumSaturationClass;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilFertilityIndices;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

/**
 * Os valores esperados vêm do Manual de Métodos de Análise de Solo (Embrapa
 * Solos, 3a ed., 2017), Parte II, Cap. 6 - Complexo Sortivo do Solo.
 */
class SoilFertilityIndicesCalculatorTest {

    private final SoilFertilityIndicesCalculator calculator = new SoilFertilityIndicesCalculator();

    private static SoilSample sampleInCmolc() {
        return new SoilSample(
                new BigDecimal("2.0"),  // Ca
                new BigDecimal("0.8"),  // Mg
                new BigDecimal("0.2"),  // K
                null,                   // Na ausente no laudo
                new BigDecimal("0.4"),  // Al
                new BigDecimal("4.0"),  // H+Al
                CationUnit.CMOLC_DM3);
    }

    @Test
    void calculate_cmolcSample_retornaIndicesDoManual() {
        SoilFertilityIndices indices = calculator.calculate(sampleInCmolc());

        assertThat(indices.sumOfBases()).isEqualByComparingTo("3.00");
        assertThat(indices.effectiveCec()).isEqualByComparingTo("3.40");
        assertThat(indices.totalCec()).isEqualByComparingTo("7.00");
        assertThat(indices.baseSaturation()).isEqualByComparingTo("42.9");
        assertThat(indices.aluminumSaturation()).isEqualByComparingTo("11.8");
    }

    @Test
    void calculate_mmolcSample_convergeParaMesmoResultado() {
        SoilSample inMmolc = new SoilSample(
                new BigDecimal("20"), new BigDecimal("8"), new BigDecimal("2"),
                null, new BigDecimal("4"), new BigDecimal("40"), CationUnit.MMOLC_DM3);

        SoilFertilityIndices fromMmolc = calculator.calculate(inMmolc);
        SoilFertilityIndices fromCmolc = calculator.calculate(sampleInCmolc());

        assertThat(fromMmolc.totalCec()).isEqualByComparingTo(fromCmolc.totalCec());
        assertThat(fromMmolc.baseSaturation()).isEqualByComparingTo(fromCmolc.baseSaturation());
        assertThat(fromMmolc.aluminumSaturation()).isEqualByComparingTo(fromCmolc.aluminumSaturation());
    }

    @Test
    void calculate_sodiumInformed_somaNaSomaDeBases() {
        SoilSample withSodium = new SoilSample(
                new BigDecimal("2.0"), new BigDecimal("0.8"), new BigDecimal("0.2"),
                new BigDecimal("0.5"), new BigDecimal("0.4"), new BigDecimal("4.0"),
                CationUnit.CMOLC_DM3);

        assertThat(calculator.calculate(withSodium).sumOfBases()).isEqualByComparingTo("3.50");
    }

    /** Laudos do IAC/SP determinam H+Al em conjunto e não informam Al trocável. */
    @Test
    void calculate_missingAluminum_retornaSaturacaoPorAluminioNula() {
        SoilSample withoutAluminum = new SoilSample(
                new BigDecimal("2.0"), new BigDecimal("0.8"), new BigDecimal("0.2"),
                null, null, new BigDecimal("4.0"), CationUnit.CMOLC_DM3);

        SoilFertilityIndices indices = calculator.calculate(withoutAluminum);

        assertThat(indices.baseSaturation()).isEqualByComparingTo("42.9");
        assertThat(indices.effectiveCec()).isNull();
        assertThat(indices.aluminumSaturation()).isNull();
        assertThat(indices.aluminumSaturationClass()).isNull();
    }

    @Test
    void calculate_aluminumSaturationOfTwelvePercent_classificaComoMedio() {
        assertThat(calculator.calculate(sampleInCmolc()).aluminumSaturationClass())
                .isEqualTo(AluminumSaturationClass.MEDIUM);
    }

    @Test
    void calculate_aluminumSaturationAboveFortyFive_classificaComoMuitoAlto() {
        SoilSample acidSoil = new SoilSample(
                new BigDecimal("0.3"), new BigDecimal("0.1"), new BigDecimal("0.1"),
                null, new BigDecimal("1.5"), new BigDecimal("6.0"), CationUnit.CMOLC_DM3);

        assertThat(calculator.calculate(acidSoil).aluminumSaturationClass())
                .isEqualTo(AluminumSaturationClass.VERY_HIGH);
    }

    /*
     * PST = 100 x Na / T, com T = CTC potencial (Guia Prático para Interpretação
     * de Resultados de Análises de Solo, Embrapa Doc. 206, 2015, p. 11). Amostra:
     * Ca 2,0 + Mg 0,8 + K 0,2 + Na 0,5 = SB 3,5; T = 3,5 + 4,0 = 7,5.
     * PST = 100 x 0,5 / 7,5 = 6,66... -> 6,7%.
     */
    @Test
    void calculate_sodiumInformed_retornaPstSobreCtcPotencial() {
        SoilSample withSodium = new SoilSample(
                new BigDecimal("2.0"), new BigDecimal("0.8"), new BigDecimal("0.2"),
                new BigDecimal("0.5"), new BigDecimal("0.4"), new BigDecimal("4.0"),
                CationUnit.CMOLC_DM3);

        SoilFertilityIndices indices = calculator.calculate(withSodium);

        assertThat(indices.sodiumSaturation()).isEqualByComparingTo("6.7");
        assertThat(indices.sodiumSaturationClass()).isEqualTo(SodiumSaturationClass.ATTENTION);
    }

    /** Laudo sem sódio: campo ausente, não zero - o mesmo tratamento do Al. */
    @Test
    void calculate_missingSodium_retornaPstNulo() {
        SoilFertilityIndices indices = calculator.calculate(sampleInCmolc());

        assertThat(indices.sodiumSaturation()).isNull();
        assertThat(indices.sodiumSaturationClass()).isNull();
    }

    @Test
    void calculate_sodiumBelowSixPercent_classificaComoNormal() {
        SoilSample lowSodium = new SoilSample(
                new BigDecimal("2.0"), new BigDecimal("0.8"), new BigDecimal("0.2"),
                new BigDecimal("0.1"), null, new BigDecimal("4.0"), CationUnit.CMOLC_DM3);

        assertThat(calculator.calculate(lowSodium).sodiumSaturationClass())
                .isEqualTo(SodiumSaturationClass.NORMAL);
    }

    /* Tabela 2 do Doc. 206 classifica como sódico a partir de PST >= 15, inclusive. */
    @Test
    void calculate_sodiumAtFifteenPercent_classificaComoSodico() {
        // Na 1,5 em T = 10,0 -> PST exatamente 15,0
        SoilSample sodicSoil = new SoilSample(
                new BigDecimal("2.0"), new BigDecimal("0.8"), new BigDecimal("0.2"),
                new BigDecimal("1.5"), null, new BigDecimal("5.5"), CationUnit.CMOLC_DM3);

        SoilFertilityIndices indices = calculator.calculate(sodicSoil);

        assertThat(indices.sodiumSaturation()).isEqualByComparingTo("15.0");
        assertThat(indices.sodiumSaturationClass()).isEqualTo(SodiumSaturationClass.SODIC);
    }

    @Test
    void calculate_sodiumInMmolc_convergeParaMesmoPst() {
        SoilSample inMmolc = new SoilSample(
                new BigDecimal("20"), new BigDecimal("8"), new BigDecimal("2"),
                new BigDecimal("5"), new BigDecimal("4"), new BigDecimal("40"),
                CationUnit.MMOLC_DM3);

        assertThat(calculator.calculate(inMmolc).sodiumSaturation()).isEqualByComparingTo("6.7");
    }

    /*
     * Empate exato na saída: SB 1,69 e T 4,00 dão V = 42,25%. A ABNT NBR 5891
     * manda o 5 seguido de zeros para o par: 42,2 (e não 42,3).
     */
    @Test
    void calculate_baseSaturationExactTie_arredondaParaOParConformeNbr5891() {
        SoilSample tie = new SoilSample(
                new BigDecimal("1.20"), new BigDecimal("0.40"), new BigDecimal("0.09"),
                null, null, new BigDecimal("2.31"), CationUnit.CMOLC_DM3);

        assertThat(calculator.calculate(tie).baseSaturation()).isEqualByComparingTo("42.2");
    }

    @Test
    void calculate_zeroTotalCec_lancaBusinessException() {
        SoilSample emptySample = new SoilSample(
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                null, BigDecimal.ZERO, BigDecimal.ZERO, CationUnit.CMOLC_DM3);

        assertThatThrownBy(() -> calculator.calculate(emptySample))
                .isInstanceOf(AgroCalculationBusinessException.class)
                .extracting("agroCalculationErrorCode")
                .isEqualTo(AgroCalculationErrorCode.AGRO_CALCULATION_ZERO_TOTAL_CEC);
    }
}
