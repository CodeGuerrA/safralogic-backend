package com.safralogic.backend.modules.agrocalculator.api.dto.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.PotassiumUnit;
import com.safralogic.backend.modules.agrocalculator.domain.exception.AgroCalculationInputException;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimingRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.agrocalculator.domain.service.LimingRequirementCalculator;

/**
 * O potássio do laudo de MG e do Cerrado vem em mg/dm3; 1 cmolc/dm3 de K = 391 mg/dm3. Vetor: 117 mg/dm3
 * valem 117 / 391 = 0,2992 cmolc/dm3.
 */
class SoilSampleRequestTest {

    private static SoilSampleRequest request(String potassium, CationUnit unit, PotassiumUnit potassiumUnit) {
        return new SoilSampleRequest(new BigDecimal("2.0"), new BigDecimal("0.8"), new BigDecimal(potassium),
                null, new BigDecimal("0.3"), new BigDecimal("4.0"), unit, potassiumUnit);
    }

    @Test
    void toDomain_potassiumInMgPerDm3_convertsByThreeHundredNinetyOne() {
        SoilSample sample = request("117", CationUnit.CMOLC_DM3, PotassiumUnit.MG_DM3).toDomain();

        assertThat(sample.potassium()).isCloseTo(new BigDecimal("0.2992"), org.assertj.core.data.Offset.offset(new BigDecimal("0.00005")));
        assertThat(sample.unit()).isEqualTo(CationUnit.CMOLC_DM3);
    }

    @Test
    void toDomain_potassiumInMgPerDmWithMmolcCations_keepsPotassiumInMmolc() {
        SoilSample sample = request("117", CationUnit.MMOLC_DM3, PotassiumUnit.MG_DM3).toDomain();

        // 0,2992 cmolc = 2,992 mmolc, a unidade dos demais teores da amostra
        assertThat(sample.potassium()).isCloseTo(new BigDecimal("2.9923"), org.assertj.core.data.Offset.offset(new BigDecimal("0.0005")));
        assertThat(sample.unit().toCmolcPerDm3(sample.potassium()))
                .isCloseTo(new BigDecimal("0.2992"), org.assertj.core.data.Offset.offset(new BigDecimal("0.00005")));
    }

    @Test
    void toDomain_potassiumUnitAbsent_keepsTheValueAsTyped() {
        SoilSample sample = request("0.3", CationUnit.CMOLC_DM3, null).toDomain();

        assertThat(sample.potassium()).isEqualByComparingTo("0.3");
    }

    @Test
    void toDomain_potassiumInCmolcWithMmolcCations_convertsToTheSampleUnit() {
        SoilSample sample = request("0.3", CationUnit.MMOLC_DM3, PotassiumUnit.CMOLC_DM3).toDomain();

        assertThat(sample.potassium()).isEqualByComparingTo("3.0");
    }

    @Test
    void toDomain_potassiumAboveThreeCmolc_throwsOutOfRange() {
        // 117 digitado como cmolc/dm3 (equivale a 45.747 mg/dm3): quase certamente é mg/dm3
        SoilSampleRequest typedAsCmolc = request("117", CationUnit.CMOLC_DM3, null);

        assertThatThrownBy(typedAsCmolc::toDomain)
                .isInstanceOf(AgroCalculationInputException.class)
                .hasMessageContaining("Potássio")
                .hasMessageContaining("mg/dm³")
                .extracting(e -> ((AgroCalculationInputException) e).getErrorCode())
                .isEqualTo(AgroCalculationErrorCode.AGRO_CALCULATION_OUT_OF_RANGE);
    }

    @Test
    void toDomain_potassiumAboveThreeCmolcInMg_throwsOutOfRange() {
        // 1.200 mg/dm3 = 3,07 cmolc/dm3, acima do teto de 3
        assertThatThrownBy(() -> request("1200", CationUnit.CMOLC_DM3, PotassiumUnit.MG_DM3).toDomain())
                .isInstanceOf(AgroCalculationInputException.class);
    }

    @Test
    void calculate_potassiumInMgPerDm3_givesPositiveDoseWhereCmolcTypingGaveZero() {
        // Ca 2,0 + Mg 0,8 + K 117 mg/dm3 (0,2992) = SB 3,0992; T = 7,0992; V1 = 43,66%; V2 = 60%, PRNT 100
        // NC = (7,0992 x 60 - 100 x 3,0992) / 100 = 1,1603 -> 1,16 t/ha
        LimingRequirement result = new LimingRequirementCalculator().calculate(
                new LimingRequirementRequest(request("117", CationUnit.CMOLC_DM3, PotassiumUnit.MG_DM3),
                        new BigDecimal("60"), new BigDecimal("100"), null, null, null, null).toDomain());

        assertThat(result.dosePerHectareTons()).isEqualByComparingTo("1.16");
    }

    @Test
    void calculate_potassiumTypedAsCmolcWithoutUnit_isRefusedInsteadOfDoseZero() {
        // Antes: K 117 cmolc dava SB 119,8, V1 96,8% e dose 0 sem aviso
        LimingRequirementRequest typedAsCmolc = new LimingRequirementRequest(
                request("117", CationUnit.CMOLC_DM3, null), new BigDecimal("60"), new BigDecimal("100"),
                null, null, null, null);

        assertThatThrownBy(typedAsCmolc::toDomain).isInstanceOf(AgroCalculationInputException.class);
    }
}
