package com.safralogic.backend.modules.agrocalculator.domain.enums;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Faixas do Guia Prático para Interpretação de Resultados de Análises de Solo
 * (Embrapa, Doc. 206, 2015): Tabela 4 (PST < 6, 6-15, > 15) e Tabela 2, que
 * fixa o limite do solo sódico em PST >= 15 - é o 15 inclusivo que decide o
 * caso de fronteira.
 */
class SodiumSaturationClassTest {

    @ParameterizedTest
    @CsvSource({
            "0.0, NORMAL",
            "5.9, NORMAL",
            "6.0, ATTENTION",
            "14.9, ATTENTION",
            "15.0, SODIC",
            "32.5, SODIC",
    })
    void of_percentValue_classificaPelaFaixaDoManual(String pst, SodiumSaturationClass esperada) {
        assertThat(SodiumSaturationClass.of(new BigDecimal(pst))).isEqualTo(esperada);
    }

    @Test
    void of_null_retornaNull() {
        assertThat(SodiumSaturationClass.of(null)).isNull();
    }

    /** A descrição é lida pelo agrônomo: precisa dizer que o alerta não fecha diagnóstico. */
    @Test
    void getDescription_sodic_avisaQueFaltaConfirmacao() {
        assertThat(SodiumSaturationClass.SODIC.getDescription()).containsIgnoringCase("confirmar");
    }
}
