package com.safralogic.backend.modules.agrocalculator.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Números da fita em pt-BR: operandos com até 4 casas, resultado na escala do visor. */
class AgronomicFormatTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "1.1764705882 | 1,1765",
            "4.0          | 4",
            "1.25         | 1,25",
            "1250         | 1.250",
            "0.00004      | 0" })
    void operand_ateQuatroCasasSemZerosADireita(String value, String expected) {
        assertThat(AgronomicFormat.operand(new BigDecimal(value))).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "3.5294117647 | 2 | 3,53",
            "5.625        | 2 | 5,62",
            "5.635        | 2 | 5,64",
            "10           | 2 | 10,00",
            "40           | 1 | 40,0",
            "12345.678    | 2 | 12.345,68" })
    void result_escalaFixaPelaNbr5891(String value, int scale, String expected) {
        assertThat(AgronomicFormat.result(new BigDecimal(value), scale)).isEqualTo(expected);
    }

    /*
     * Com arredondamento, a fita mostra o exato e a seta. O falso empate (0,3749996)
     * ganha casas: mostrado como "0,375" contradiria a NBR 5891, que levaria a 0,38.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "3.75          | 2 | 3,75",
            "3.5294117647  | 2 | 3,5294 → 3,53",
            "0.375         | 2 | 0,375 → 0,38",
            "0.125         | 2 | 0,125 → 0,12",
            "0.3749996     | 2 | 0,3749996 → 0,37",
            "40            | 1 | 40,0",
            "36.0810810810 | 1 | 36,0811 → 36,1" })
    void rounded_mostraOExatoQuandoArredonda(String value, int scale, String expected) {
        assertThat(AgronomicFormat.rounded(new BigDecimal(value), scale)).isEqualTo(expected);
    }
}
