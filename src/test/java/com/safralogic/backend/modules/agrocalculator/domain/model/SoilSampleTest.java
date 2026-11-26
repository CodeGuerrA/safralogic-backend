package com.safralogic.backend.modules.agrocalculator.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.PotassiumUnit;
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

    @Test
    void ofManualEntry_potassiumInMgPerDm3_isStoredInTheSampleUnit() {
        SoilSample sample = SoilSample.ofManualEntry(new BigDecimal("2.0"), new BigDecimal("0.8"),
                new BigDecimal("117"), PotassiumUnit.MG_DM3, null, new BigDecimal("0.3"), new BigDecimal("4.0"),
                CationUnit.CMOLC_DM3);

        // 117 / 391 = 0,2992 cmolc/dm3; SB = 2,0 + 0,8 + 0,2992 = 3,0992
        assertThat(sample.sumOfBases()).isCloseTo(new BigDecimal("3.0992"),
                org.assertj.core.data.Offset.offset(new BigDecimal("0.00005")));
    }

    @Test
    void ofManualEntry_potassiumAboveTheCeiling_isRefusedAsOutOfRange() {
        assertThatThrownBy(() -> SoilSample.ofManualEntry(new BigDecimal("2.0"), new BigDecimal("0.8"),
                new BigDecimal("117"), null, null, new BigDecimal("0.3"), new BigDecimal("4.0"),
                CationUnit.CMOLC_DM3))
                .isInstanceOf(AgroCalculationInputException.class)
                .extracting(e -> ((AgroCalculationInputException) e).getErrorCode())
                .isEqualTo(AgroCalculationErrorCode.AGRO_CALCULATION_OUT_OF_RANGE);
    }
}
