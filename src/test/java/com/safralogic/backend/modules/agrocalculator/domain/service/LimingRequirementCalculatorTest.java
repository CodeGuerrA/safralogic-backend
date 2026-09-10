package com.safralogic.backend.modules.agrocalculator.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.dto.LimingRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimingRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

/**
 * Método da saturação por bases: NC (t/ha) = T x (V2 - V1)/100 x f, com
 * f = 100/PRNT. Fonte: SOUSA & LOBATO, Correção do Solo e Adubação da Cultura
 * da Soja, Circular Técnica 33, Embrapa-CPAC, 1996.
 *
 * A amostra base tem SB = 4,0 e H+Al = 6,0, logo T = 10,0 cmolc/dm3 e V1 = 40%.
 */
class LimingRequirementCalculatorTest {

    private final LimingRequirementCalculator calculator = new LimingRequirementCalculator();

    private static SoilSample sampleWithFortyPercentBaseSaturation() {
        return new SoilSample(
                new BigDecimal("2.5"), new BigDecimal("1.2"), new BigDecimal("0.3"),
                null, new BigDecimal("0.4"), new BigDecimal("6.0"), CationUnit.CMOLC_DM3);
    }

    private static LimingRequirementDomainRequest request(String target, String prnt, String area) {
        return new LimingRequirementDomainRequest(
                sampleWithFortyPercentBaseSaturation(),
                new BigDecimal(target),
                new BigDecimal(prnt),
                area == null ? null : new BigDecimal(area));
    }

    @Test
    void calculate_prntOfOneHundred_retornaDoseSemFatorDeCorrecao() {
        LimingRequirement result = calculator.calculate(request("70", "100", null));

        assertThat(result.currentBaseSaturation()).isEqualByComparingTo("40.0");
        assertThat(result.totalCec()).isEqualByComparingTo("10.00");
        assertThat(result.correctionFactor()).isEqualByComparingTo("1.00");
        assertThat(result.dosePerHectareTons()).isEqualByComparingTo("3.00");
    }

    @Test
    void calculate_prntBelowOneHundred_aumentaDosePeloFatorDeCorrecao() {
        LimingRequirement result = calculator.calculate(request("70", "85", null));

        assertThat(result.correctionFactor()).isEqualByComparingTo("1.18");
        assertThat(result.dosePerHectareTons()).isEqualByComparingTo("3.53");
    }

    /** V2 = 50% é o alvo usual no Cerrado (Circular Técnica 33). */
    @Test
    void calculate_cerradoTarget_retornaDoseMenor() {
        assertThat(calculator.calculate(request("50", "100", null)).dosePerHectareTons())
                .isEqualByComparingTo("1.00");
    }

    @Test
    void calculate_currentAboveTarget_retornaDoseZero() {
        LimingRequirement result = calculator.calculate(request("35", "100", null));

        assertThat(result.dosePerHectareTons()).isEqualByComparingTo("0.00");
        assertThat(result.totalTons()).isNull();
    }

    @Test
    void calculate_areaInformed_retornaTotalDaArea() {
        LimingRequirement result = calculator.calculate(request("70", "100", "12.5"));

        assertThat(result.totalTons()).isEqualByComparingTo("37.50");
    }

    @Test
    void calculate_areaNotInformed_retornaTotalNulo() {
        assertThat(calculator.calculate(request("70", "100", null)).totalTons()).isNull();
    }

    @Test
    void calculate_zeroPrnt_lancaBusinessException() {
        assertThatThrownBy(() -> calculator.calculate(request("70", "0", null)))
                .isInstanceOf(AgroCalculationBusinessException.class)
                .extracting("agroCalculationErrorCode")
                .isEqualTo(AgroCalculationErrorCode.AGRO_CALCULATION_NEGATIVE_VALUE);
    }

    @Test
    void calculate_missingTargetBaseSaturation_lancaBusinessException() {
        LimingRequirementDomainRequest withoutTarget = new LimingRequirementDomainRequest(
                sampleWithFortyPercentBaseSaturation(), null, new BigDecimal("100"), null);

        assertThatThrownBy(() -> calculator.calculate(withoutTarget))
                .isInstanceOf(AgroCalculationBusinessException.class)
                .extracting("agroCalculationErrorCode")
                .isEqualTo(AgroCalculationErrorCode.AGRO_CALCULATION_MISSING_VALUE);
    }
}
