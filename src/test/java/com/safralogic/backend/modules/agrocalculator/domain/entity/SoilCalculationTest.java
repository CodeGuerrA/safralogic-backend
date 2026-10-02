package com.safralogic.backend.modules.agrocalculator.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;

/**
 * O registro é um snapshot: guarda a fórmula e a fonte vigentes no momento do
 * cálculo. Se o enum for atualizado depois, o histórico não pode mudar de
 * versão sozinho - é isso que dá rastreabilidade ao laudo assinado.
 */
class SoilCalculationTest {

    @Test
    void of_limingMethod_copiaFormulaEFonteDoMetodo() {
        SoilCalculation calculation = SoilCalculation.of(
                7L, 3L, AgronomicMethod.LIMING_BASE_SATURATION,
                Map.of("targetBaseSaturation", 70), Map.of("dosePerHectareTons", "3.53"), null, "user-123");

        assertThat(calculation.getFieldId()).isEqualTo(7L);
        assertThat(calculation.getCycleId()).isEqualTo(3L);
        assertThat(calculation.getMethod()).isEqualTo(AgronomicMethod.LIMING_BASE_SATURATION);
        assertThat(calculation.getMethodName()).isEqualTo(AgronomicMethod.LIMING_BASE_SATURATION.getMethodName());
        assertThat(calculation.getFormula()).isEqualTo(AgronomicMethod.LIMING_BASE_SATURATION.getFormula());
        assertThat(calculation.getSource()).contains("Circular Técnica, 33");
        assertThat(calculation.getCreatedBy()).isEqualTo("user-123");
        // CALC-11: as premissas do dia entram no snapshot, como a fórmula e a fonte.
        assertThat(calculation.getAssumptions()).isEqualTo(AgronomicMethod.LIMING_BASE_SATURATION.getAssumptions());
    }

    /** Limites das colunas method_name/formula/source em SoilCalculationJpaEntity. */
    @ParameterizedTest
    @EnumSource(AgronomicMethod.class)
    void of_everyMethod_cabeNasColunasDoHistorico(AgronomicMethod method) {
        SoilCalculation calculation = SoilCalculation.of(7L, null, method, Map.of(), Map.of(), null, "user-123");

        assertThat(calculation.getMethodName()).hasSizeLessThanOrEqualTo(200);
        assertThat(calculation.getFormula()).hasSizeLessThanOrEqualTo(500);
        assertThat(calculation.getSource()).hasSizeLessThanOrEqualTo(1000);
    }

    @Test
    void of_noActiveCycle_aceitaCycleIdNulo() {
        SoilCalculation calculation = SoilCalculation.of(
                7L, null, AgronomicMethod.GYPSUM_CLAY_CONTENT,
                Map.of("clayContent", 35), Map.of("dosePerHectareKg", "1750"), null, "user-123");

        assertThat(calculation.getCycleId()).isNull();
        assertThat(calculation.getSource()).contains("Circular Técnica, 32");
    }
}
