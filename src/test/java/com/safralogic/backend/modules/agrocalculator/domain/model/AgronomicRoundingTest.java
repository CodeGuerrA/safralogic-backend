package com.safralogic.backend.modules.agrocalculator.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Exemplos da ABNT NBR 5891 (regras de arredondamento na numeração decimal):
 * abaixo de 5 mantém, acima de 5 sobe, e 5 seguido só de zeros vai para o par.
 */
class AgronomicRoundingTest {

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "4.8499, 4.8",   // regra 1: algarismo seguinte < 5
            "4.8501, 4.9",   // regra 2: 5 seguido de algarismo diferente de zero
            "4.8505, 4.9",
            "4.8500, 4.8",   // regra 3: 5 seguido só de zeros, 8 é par -> mantém
            "4.7500, 4.8",   // regra 3: 7 é ímpar -> sobe para o par
    })
    void round_exemplosDaNbr5891_arredondaConformeANorma(String value, String expected) {
        assertThat(AgronomicRounding.round(new BigDecimal(value), 1)).isEqualByComparingTo(expected);
    }

    @Test
    void round_null_devolveNull() {
        assertThat(AgronomicRounding.round(null, 1)).isNull();
    }
}
