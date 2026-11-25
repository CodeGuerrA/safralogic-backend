package com.safralogic.backend.modules.agrocalculator.domain.enums;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** O nome curto do método de calagem: o mesmo da lista é lido de volta, com o número e a observação do botão. */
class LimingMethodLabelTest {

    @Test
    void parse_buttonLabelWithNumberAndNote_returnsTheMethod() {
        assertThat(LimingMethodLabel.parse("1. Saturação por bases (padrão da região)"))
                .contains(AgronomicMethod.LIMING_BASE_SATURATION);
        assertThat(LimingMethodLabel.parse("neutralizacao do al e elevacao de ca+mg"))
                .contains(AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM);
    }

    @Test
    void parse_codeTheAssistantSends_returnsTheMethod() {
        assertThat(LimingMethodLabel.parse("smp")).contains(AgronomicMethod.LIMING_SMP_INDEX);
        assertThat(LimingMethodLabel.parse("ALUMINUM_CALCIUM_MAGNESIUM"))
                .contains(AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM);
    }

    @Test
    void parse_unknownOrEmpty_returnsNothing() {
        assertThat(LimingMethodLabel.parse("MAGIC")).isEmpty();
        assertThat(LimingMethodLabel.parse(" ")).isEmpty();
        assertThat(LimingMethodLabel.parse(null)).isEmpty();
    }

    @Test
    void of_everyLimingMethod_hasAShortLabelThatParsesBack() {
        for (LimingMethodLabel label : LimingMethodLabel.values()) {
            AgronomicMethod method = LimingMethodLabel.parse(label.name()).orElseThrow();
            assertThat(LimingMethodLabel.parse(LimingMethodLabel.of(method))).contains(method);
        }
    }
}
