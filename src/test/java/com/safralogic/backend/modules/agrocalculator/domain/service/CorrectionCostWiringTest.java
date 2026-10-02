package com.safralogic.backend.modules.agrocalculator.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.dto.AluminumCalciumMagnesiumLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.Boletim100GypsumDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.GypsumRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.LimingRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CropCycleType;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;
import com.safralogic.backend.modules.agrocalculator.domain.model.AluminumCalciumMagnesiumLiming;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationStep;
import com.safralogic.backend.modules.agrocalculator.domain.model.GypsumRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimingRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.ProductPrice;
import com.safralogic.backend.modules.agrocalculator.domain.model.SmpLiming;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

/**
 * CALC-10: cada método com dose de corretivo cobra pela dose que ele mesmo aplicou, e os
 * passos de custo vêm no fim da fita (no SMP, logo depois da dose da tabela). Sem preço,
 * nada muda. As contas do custo estão em CorrectionCostsTest; aqui é a ligação.
 */
class CorrectionCostWiringTest {

    private static final ProductPrice PRICE = ProductPrice.of(new BigDecimal("200"), null);

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    private static List<String> labels(List<CalculationStep> steps) {
        return steps.stream().map(CalculationStep::label).toList();
    }

    /* Manual MG, exemplo de V%: dose 4,60 t/ha → 4,60 × 200 = 920,00; área 10 ha → 46,00 t × 200 = 9.200,00. */
    @Test
    void baseSaturation() {
        SoilSample sample = new SoilSample(d("0.1"), d("0.1"), d("0.01"), null, d("0.8"), d("7.8"),
                CationUnit.CMOLC_DM3);
        LimingRequirement result = new LimingRequirementCalculator().calculate(
                new LimingRequirementDomainRequest(sample, d("60"), d("100"), d("10"), null, PRICE));

        assertThat(result.dosePerHectareTons()).isEqualByComparingTo("4.60");
        assertThat(result.cost().costPerHectare()).isEqualByComparingTo("920.00");
        assertThat(result.cost().totalCost()).isEqualByComparingTo("9200.00");
        assertThat(labels(result.steps())).endsWith("Custo da tonelada efetiva", "Custo por hectare",
                "Custo do talhão");
        // A dose como no visor (4,60), não 4,6: é a que se compra.
        assertThat(result.steps().get(result.steps().size() - 2).substitution()).isEqualTo("4,60 × 200 = 920,00");
        assertThat(result.steps().get(result.steps().size() - 1).substitution()).isEqualTo("46,00 × 200 = 9.200,00");
    }

    /* Tabela 5.2: SMP 5,7 e pH 6,0 → 4,8 t/ha → 4,80 × 200 = 960,00. */
    @Test
    void smp_costsTheTableDose() {
        SmpLiming result = new SmpLimingCalculator().calculate(new SmpLimingDomainRequest(d("5.7"),
                TargetPh.PH_6_0, d("100"), null, null, null, null, null, PRICE));

        assertThat(result.cost().costPerHectare()).isEqualByComparingTo("960.00");
        assertThat(labels(result.steps())).endsWith("Custo da tonelada efetiva", "Custo por hectare");
    }

    /* 5ª Aproximação, cafeeiro pela argila: 4,94 t/ha → 4,94 × 200 = 988,00. */
    @Test
    void aluminumCalciumMagnesium() {
        SoilSample sample = new SoilSample(d("0.1"), d("0.1"), d("0.01"), null, d("0.8"), d("7.8"),
                CationUnit.CMOLC_DM3);
        AluminumCalciumMagnesiumLiming result = new AluminumCalciumMagnesiumLimingCalculator().calculate(
                new AluminumCalciumMagnesiumLimingDomainRequest(sample, d("60"), null, d("25"), d("3.5"),
                        d("100"), null, null, null, PRICE));

        assertThat(result.cost().costPerHectare()).isEqualByComparingTo("988.00");
    }

    /* CT 32, anual: 50 × 35 = 1.750 kg/ha → 1,75 t × 200 = 350,00; sem tonelada efetiva (não há PRNT). */
    @Test
    void gypsumCt32() {
        GypsumRequirement result = new GypsumRequirementCalculator().calculate(new GypsumRequirementDomainRequest(
                d("35"), ClayUnit.PERCENT, CropCycleType.ANNUAL, null, null, null, null, PRICE));

        assertThat(result.cost().costPerHectare()).isEqualByComparingTo("350.00");
        assertThat(result.cost().effectiveTonCost()).isNull();
        assertThat(labels(result.steps())).endsWith("Custo por hectare");
    }

    /* Boletim 100: 6 × 600 = 3.600 kg/ha → 3,6 t × 200 = 720,00. */
    @Test
    void gypsumBoletim100() {
        GypsumRequirement result = new Boletim100GypsumCalculator().calculate(new Boletim100GypsumDomainRequest(
                d("600"), ClayUnit.G_KG, null, null, null, null, null, PRICE));

        assertThat(result.cost().costPerHectare()).isEqualByComparingTo("720.00");
    }

    @Test
    void withoutPrice_nothingChanges() {
        GypsumRequirement result = new GypsumRequirementCalculator().calculate(new GypsumRequirementDomainRequest(
                d("35"), ClayUnit.PERCENT, CropCycleType.ANNUAL, null, null, null, null));

        assertThat(result.cost()).isNull();
        assertThat(labels(result.steps())).doesNotContain("Custo por hectare");
    }
}
