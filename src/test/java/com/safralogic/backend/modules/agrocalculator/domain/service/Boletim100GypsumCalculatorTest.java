package com.safralogic.backend.modules.agrocalculator.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.dto.Boletim100GypsumDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.Boletim100GypsumCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.GypsumRecommendation;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationStep;
import com.safralogic.backend.modules.agrocalculator.domain.model.GypsumRequirement;

/**
 * Gesso pelo Boletim 100 (RAIJ et al., IAC, 2. ed., 1996), item 6.4: "em solos com teores de
 * Ca2+ inferiores a 4 mmolc/dm3 e/ou com saturação de alumínio acima de 40%, pode-se esperar
 * efeito [...] NG = 6 x argila; onde, NG é a necessidade de gesso em kg/ha, e o teor de argila
 * é dado em g/kg". Café e alfafa (com as leguminosas forrageiras do Grupo I) pedem saturação
 * de alumínio acima de 50%; a cana, acima de 40%.
 *
 * O manual não traz exemplo resolvido de gesso: os oráculos são a fórmula literal com as contas
 * feitas à mão e as fronteiras exatas do texto ("inferiores a" e "acima de" são estritos).
 */
class Boletim100GypsumCalculatorTest {

    private final Boletim100GypsumCalculator calculator = new Boletim100GypsumCalculator();

    private static BigDecimal d(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    private static Boletim100GypsumDomainRequest request(String clay, ClayUnit clayUnit, Boletim100GypsumCrop crop,
            String aluminumSaturation, String calcium, CationUnit calciumUnit, String area) {
        return new Boletim100GypsumDomainRequest(d(clay), clayUnit, crop, d(aluminumSaturation), d(calcium),
                calciumUnit, d(area));
    }

    private static Boletim100GypsumDomainRequest clayOnly(String clay, ClayUnit unit) {
        return request(clay, unit, null, null, null, null, null);
    }

    private GypsumRecommendation indication(Boletim100GypsumCrop crop, String aluminumSaturation,
            String calciumMmolc) {
        return calculator.calculate(request("350", ClayUnit.G_KG, crop, aluminumSaturation, calciumMmolc,
                CationUnit.MMOLC_DM3, null)).recommendation();
    }

    /* NG = 6 × 600 = 3.600 kg/ha: a argila do laudo paulista já vem em g/kg. */
    @Test
    void dose_isSixTimesTheClayInGramsPerKilogram() {
        GypsumRequirement result = calculator.calculate(clayOnly("600", ClayUnit.G_KG));

        assertThat(result.dosePerHectareKg()).isEqualByComparingTo("3600");
        assertThat(result.method()).isEqualTo(AgronomicMethod.GYPSUM_BOLETIM_100);
    }

    /* 35% = 350 g/kg → 6 × 350 = 2.100 kg/ha. */
    @Test
    void clayInPercent_isConvertedToGramsPerKilogram() {
        GypsumRequirement result = calculator.calculate(clayOnly("35", ClayUnit.PERCENT));

        assertThat(result.dosePerHectareKg()).isEqualByComparingTo("2100");
    }

    /* 35,33% = 353,3 g/kg → 6 × 353,3 = 2.119,8 → 2.120 kg/ha (NBR 5891). */
    @Test
    void dose_isRoundedToWholeKilograms() {
        GypsumRequirement result = calculator.calculate(clayOnly("35.33", ClayUnit.PERCENT));

        assertThat(result.dosePerHectareKg()).isEqualByComparingTo("2120");
    }

    @Test
    void areaInformed_returnsTheTotal() {
        GypsumRequirement result = calculator.calculate(
                request("350", ClayUnit.G_KG, null, null, null, null, "10"));

        assertThat(result.totalKg()).isEqualByComparingTo("21000");
    }

    /* Critério geral: saturação de alumínio "acima de 40%" — 40 ainda não indica. */
    @Test
    void generalCriterion_aluminumSaturationAboveForty() {
        assertThat(indication(null, "40", "10")).isEqualTo(GypsumRecommendation.NOT_RECOMMENDED);
        assertThat(indication(null, "40.1", "10")).isEqualTo(GypsumRecommendation.RECOMMENDED);
    }

    /* Ca "inferiores a 4 mmolc/dm3" — 4 ainda não indica. */
    @Test
    void generalCriterion_calciumBelowFourMillimoles() {
        assertThat(indication(null, "10", "4")).isEqualTo(GypsumRecommendation.NOT_RECOMMENDED);
        assertThat(indication(null, "10", "3.9")).isEqualTo(GypsumRecommendation.RECOMMENDED);
    }

    /* Laudo em cmolc/dm3: 0,39 cmolc = 3,9 mmolc, abaixo de 4. */
    @Test
    void calciumInCentimoles_isComparedInTheManualUnit() {
        GypsumRequirement result = calculator.calculate(request("350", ClayUnit.G_KG, null, "10", "0.39",
                CationUnit.CMOLC_DM3, null));

        assertThat(result.recommendation()).isEqualTo(GypsumRecommendation.RECOMMENDED);
        assertThat(result.steps().get(0).substitution()).isEqualTo("Ca 3,9 < 4 mmolc/dm³: indicado");
    }

    /* Café: "saturação de alumínio acima de 50%" — m% 45 indica no geral, mas não no café. */
    @Test
    void coffee_usesTheFiftyPercentLimit() {
        assertThat(indication(Boletim100GypsumCrop.GENERAL, "45", "10"))
                .isEqualTo(GypsumRecommendation.RECOMMENDED);
        assertThat(indication(Boletim100GypsumCrop.COFFEE, "45", "10"))
                .isEqualTo(GypsumRecommendation.NOT_RECOMMENDED);
        assertThat(indication(Boletim100GypsumCrop.COFFEE, "50.1", "10"))
                .isEqualTo(GypsumRecommendation.RECOMMENDED);
    }

    @Test
    void alfalfaAndSugarcane_followTheirOwnLimits() {
        assertThat(indication(Boletim100GypsumCrop.ALFALFA_GROUP_I_LEGUMES, "45", "10"))
                .isEqualTo(GypsumRecommendation.NOT_RECOMMENDED);
        assertThat(indication(Boletim100GypsumCrop.SUGARCANE, "45", "10"))
                .isEqualTo(GypsumRecommendation.RECOMMENDED);
    }

    /* O Ca não muda com a cultura: 4 mmolc/dm3 em todas. */
    @Test
    void coffee_keepsTheCalciumLimit() {
        assertThat(indication(Boletim100GypsumCrop.COFFEE, "10", "3.9"))
                .isEqualTo(GypsumRecommendation.RECOMMENDED);
    }

    @Test
    void withoutSubsoilData_theIndicationIsUndetermined() {
        GypsumRequirement result = calculator.calculate(clayOnly("350", ClayUnit.G_KG));

        assertThat(result.recommendation()).isEqualTo(GypsumRecommendation.UNDETERMINED);
        assertThat(result.recommendationReason()).contains("20-40");
    }

    @Test
    void reasons_citeTheManualLimits() {
        GypsumRequirement aluminum = calculator.calculate(request("350", ClayUnit.G_KG,
                Boletim100GypsumCrop.COFFEE, "55", null, null, null));
        GypsumRequirement healthy = calculator.calculate(request("350", ClayUnit.G_KG, null, "10", "12",
                CationUnit.MMOLC_DM3, null));

        assertThat(aluminum.recommendationReason()).contains("55%").contains("50%").doesNotContain("%%");
        assertThat(healthy.recommendationReason()).contains("40%").contains("4 mmolc/dm³");
    }

    /*
     * Fita: argila de % para g/kg (35 × 10 = 350), indicação (m% 45 > 40), NG = 6 × 350 = 2.100
     * e total 2.100 × 12,5 = 26.250 kg.
     */
    @Test
    void tape_showsEveryStep() {
        GypsumRequirement result = calculator.calculate(
                request("35", ClayUnit.PERCENT, null, "45", null, null, "12.5"));

        assertThat(result.steps()).extracting(CalculationStep::label).containsExactly(
                "Argila em g/kg", "Indicação do gesso", "Necessidade de gesso (NG)", "Total para a área");
        assertThat(result.steps()).extracting(CalculationStep::formula).containsExactly(
                "argila (g/kg) = argila (%) × 10",
                "m% > 40 ou Ca < 4 mmolc/dm³ na camada de 20-40 cm",
                "NG = 6 × argila (g/kg)",
                "Total = NG × área");
        assertThat(result.steps()).extracting(CalculationStep::substitution).containsExactly(
                "35 × 10 = 350",
                "m% 45 > 40: indicado",
                "6 × 350 = 2.100",
                "2.100 × 12,5 = 26.250");
        assertThat(result.steps().get(2).unit()).isEqualTo("kg/ha");
        assertThat(result.steps().get(2).reference()).isEqualTo("Boletim 100 (IAC, 1996), item 6.4");
    }

    @Test
    void tape_healthySubsoil_explainsWhy() {
        GypsumRequirement result = calculator.calculate(request("350", ClayUnit.G_KG,
                Boletim100GypsumCrop.COFFEE, "45", "12", CationUnit.MMOLC_DM3, null));

        assertThat(result.steps().get(0).formula())
                .isEqualTo("m% > 50 ou Ca < 4 mmolc/dm³ na camada de 20-40 cm");
        assertThat(result.steps().get(0).substitution())
                .isEqualTo("m% 45 ≤ 50 e Ca 12 ≥ 4 mmolc/dm³: não indicado");
    }

    @Test
    void missingOrNegativeClay_isRefused() {
        assertThatThrownBy(() -> calculator.calculate(request(null, ClayUnit.G_KG, null, null, null, null, null)))
                .isInstanceOf(AgroCalculationBusinessException.class);
        assertThatThrownBy(() -> calculator.calculate(clayOnly("-1", ClayUnit.G_KG)))
                .isInstanceOf(AgroCalculationBusinessException.class);
    }
}
