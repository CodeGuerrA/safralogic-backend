package com.safralogic.backend.modules.agrocalculator.domain.model;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.exception.AgroCalculationInputException;

/**
 * A amostra é validada na construção: nenhum cálculo deve receber um laudo
 * impossível.
 */
class SoilSampleTest {

    @Test
    void constructor_negativeCalcium_throwsInputException() {
        assertThatThrownBy(() -> new SoilSample(
                new BigDecimal("-1.0"), new BigDecimal("0.8"), new BigDecimal("0.2"),
                null, null, new BigDecimal("4.0"), CationUnit.CMOLC_DM3))
                .isInstanceOf(AgroCalculationInputException.class)
                .extracting("errorCode")
                .isEqualTo(AgroCalculationErrorCode.AGRO_CALCULATION_NEGATIVE_VALUE);
    }

    @Test
    void constructor_missingPotentialAcidity_throwsInputException() {
        assertThatThrownBy(() -> new SoilSample(
                new BigDecimal("2.0"), new BigDecimal("0.8"), new BigDecimal("0.2"),
                null, null, null, CationUnit.CMOLC_DM3))
                .isInstanceOf(AgroCalculationInputException.class)
                .extracting("errorCode")
                .isEqualTo(AgroCalculationErrorCode.AGRO_CALCULATION_MISSING_VALUE);
    }
}
