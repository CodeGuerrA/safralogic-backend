package com.safralogic.backend.modules.ai.infrastructure.agent.tools;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EditsTest {

    /** O cartão de confirmação escreve número como a pessoa lê: vírgula decimal e ponto de milhar. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "120.5000 | 120,5",
            "100      | 100",
            "4.0469   | 4,0469",
            "1234.5   | 1.234,5",
            "0.25     | 0,25",
            "-3.10    | -3,1" })
    void decimal_writesTheNumberInBrazilianPortuguese(String value, String expected) {
        assertThat(Edits.decimal(new BigDecimal(value))).isEqualTo(expected);
    }
}
