package com.safralogic.backend.modules.agrocalculator.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.dto.GypsumRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CropCycleType;
import com.safralogic.backend.modules.agrocalculator.domain.enums.GypsumRecommendation;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationStep;
import com.safralogic.backend.modules.agrocalculator.domain.model.GypsumRequirement;

/**
 * Dose de gesso e critério de indicação conforme SOUSA, LOBATO & REIN,
 * Uso de Gesso Agrícola nos Solos do Cerrado, Circular Técnica 32,
 * Embrapa Cerrados, 2005: "Culturas anuais: D.G. (kg/ha) = 50 x Argila (%)";
 * "Culturas perenes: D.G. (kg/ha) = 75 x Argila (%)".
 */
class GypsumRequirementCalculatorTest {

    private final GypsumRequirementCalculator calculator = new GypsumRequirementCalculator();

    private static GypsumRequirementDomainRequest request(
            String clay, ClayUnit clayUnit, CropCycleType cycle,
            String aluminumSaturation, String calcium, String area) {
        return new GypsumRequirementDomainRequest(
                new BigDecimal(clay),
                clayUnit,
                cycle,
                aluminumSaturation == null ? null : new BigDecimal(aluminumSaturation),
                calcium == null ? null : new BigDecimal(calcium),
                CationUnit.CMOLC_DM3,
                area == null ? null : new BigDecimal(area));
    }

    @Test
    void calculate_annualCrop_multiplicaArgilaPorCinquenta() {
        GypsumRequirement result = calculator.calculate(
                request("35", ClayUnit.PERCENT, CropCycleType.ANNUAL, null, null, null));

        assertThat(result.dosePerHectareKg()).isEqualByComparingTo("1750");
    }

    @Test
    void calculate_perennialCrop_multiplicaArgilaPorSetentaECinco() {
        GypsumRequirement result = calculator.calculate(
                request("35", ClayUnit.PERCENT, CropCycleType.PERENNIAL, null, null, null));

        assertThat(result.dosePerHectareKg()).isEqualByComparingTo("2625");
    }

    /** Laudos que expressam argila em g/kg: 350 g/kg equivalem a 35%. */
    @Test
    void calculate_clayInGramsPerKilogram_convergeParaMesmaDose() {
        GypsumRequirement result = calculator.calculate(
                request("350", ClayUnit.G_KG, CropCycleType.ANNUAL, null, null, null));

        assertThat(result.dosePerHectareKg()).isEqualByComparingTo("1750");
    }

    @Test
    void calculate_aluminumSaturationAboveTwenty_recomendaGessagem() {
        GypsumRequirement result = calculator.calculate(
                request("35", ClayUnit.PERCENT, CropCycleType.ANNUAL, "25", "1.0", null));

        assertThat(result.recommendation()).isEqualTo(GypsumRecommendation.RECOMMENDED);
        assertThat(result.recommendationReason()).containsIgnoringCase("alumínio")
                .contains("25%").doesNotContain("%%");
    }

    @Test
    void calculate_lowSubsurfaceCalcium_recomendaGessagem() {
        GypsumRequirement result = calculator.calculate(
                request("35", ClayUnit.PERCENT, CropCycleType.ANNUAL, "10", "0.3", null));

        assertThat(result.recommendation()).isEqualTo(GypsumRecommendation.RECOMMENDED);
        assertThat(result.recommendationReason()).containsIgnoringCase("cálcio");
    }

    @Test
    void calculate_healthySubsoil_naoRecomendaGessagem() {
        GypsumRequirement result = calculator.calculate(
                request("35", ClayUnit.PERCENT, CropCycleType.ANNUAL, "10", "1.0", null));

        assertThat(result.recommendation()).isEqualTo(GypsumRecommendation.NOT_RECOMMENDED);
        assertThat(result.dosePerHectareKg()).isEqualByComparingTo("1750");
        assertThat(result.recommendationReason()).contains("20%").doesNotContain("%%");
    }

    @Test
    void calculate_missingSubsurfaceData_retornaRecomendacaoIndefinida() {
        GypsumRequirement result = calculator.calculate(
                request("35", ClayUnit.PERCENT, CropCycleType.ANNUAL, null, null, null));

        assertThat(result.recommendation()).isEqualTo(GypsumRecommendation.UNDETERMINED);
        assertThat(result.recommendationReason()).contains("20-40");
    }

    @Test
    void calculate_areaInformed_retornaTotalDaArea() {
        GypsumRequirement result = calculator.calculate(
                request("35", ClayUnit.PERCENT, CropCycleType.ANNUAL, null, null, "10"));

        assertThat(result.totalKg()).isEqualByComparingTo("17500");
    }

    /*
     * Fita do gesso (Circular Técnica 32): argila de g/kg para % (350 ÷ 10 = 35), a
     * indicação pela subsuperfície (m% 25 > 20), a dose 50 × 35 = 1.750 kg/ha e o
     * total 1.750 × 12,5 = 21.875 kg.
     */
    @Test
    void calculate_passoAPasso_argilaEmGKgEIndicacaoPeloAluminio() {
        GypsumRequirement result = calculator.calculate(
                request("350", ClayUnit.G_KG, CropCycleType.ANNUAL, "25", null, "12.5"));

        assertThat(result.steps()).extracting(CalculationStep::label).containsExactly(
                "Argila em %", "Indicação do gesso", "Dose de gesso (DG)", "Total para a área");
        assertThat(result.steps()).extracting(CalculationStep::substitution).containsExactly(
                "350 ÷ 10 = 35,0",
                "m% 25 > 20: indicado",
                "50 × 35 = 1.750",
                "1.750 × 12,5 = 21.875");
        assertThat(result.steps().get(2).reference()).isEqualTo("Circular Técnica 32 (Embrapa Cerrados)");
        assertThat(result.steps().get(2).unit()).isEqualTo("kg/ha");
    }

    /* Perene, argila em %: 75 × 35,33 = 2.649,75 → 2.650 (NBR 5891); indicação pelo cálcio. */
    @Test
    void calculate_passoAPasso_perenePelaIndicacaoDoCalcio() {
        GypsumRequirement result = calculator.calculate(
                request("35.33", ClayUnit.PERCENT, CropCycleType.PERENNIAL, "10", "0.3", null));

        assertThat(result.steps()).extracting(CalculationStep::substitution).containsExactly(
                "Ca 0,3 < 0,5 cmolc/dm³: indicado",
                "75 × 35,33 = 2.649,75 → 2.650");
        assertThat(result.dosePerHectareKg()).isEqualByComparingTo("2650");
    }

    @Test
    void calculate_passoAPasso_subsuperficieSemImpedimento_explicaANaoIndicacao() {
        GypsumRequirement result = calculator.calculate(
                request("35", ClayUnit.PERCENT, CropCycleType.ANNUAL, "10", "1.2", null));

        assertThat(result.steps().get(0).substitution())
                .isEqualTo("m% 10 ≤ 20 e Ca 1,2 ≥ 0,5 cmolc/dm³: não indicado");
    }

    @Test
    void calculate_passoAPasso_formulaDiz_queAvaliaSoAcamadaInformadaEQueACt32Considera2040e4060() {
        GypsumRequirement result = calculator.calculate(
                request("35", ClayUnit.PERCENT, CropCycleType.ANNUAL, "10", "1.2", null));

        assertThat(result.steps().get(0).formula()).isEqualTo(
                "m% > 20 ou Ca < 0,5 cmolc/dm³ na camada subsuperficial informada (a CT 32 considera 20-40 e 40-60 cm)");
    }

    @Test
    void calculate_passoAPasso_semDadosDaSubsuperficie_indicacaoIndeterminada() {
        GypsumRequirement result = calculator.calculate(
                request("35", ClayUnit.PERCENT, CropCycleType.ANNUAL, null, null, null));

        assertThat(result.steps().get(0).substitution())
                .isEqualTo("sem m% nem Ca da subsuperfície: indicação indeterminada");
    }
}
