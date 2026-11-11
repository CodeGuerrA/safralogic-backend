package com.safralogic.backend.modules.agrocalculator.domain.enums;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import org.junit.jupiter.api.Test;

/**
 * Todo código de erro da calculadora tem título e detalhe em messages.properties. Sem a entrada, o tratador
 * global devolve a própria chave técnica ("agro-calculation.out-of-range") como mensagem ao usuário.
 */
class AgroCalculationErrorMessagesTest {

    @Test
    void everyErrorCode_hasATitleAndADetailInPortuguese() throws IOException {
        Properties messages = new Properties();
        try (InputStream in = getClass().getResourceAsStream("/messages.properties")) {
            messages.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }

        for (AgroCalculationErrorCode code : AgroCalculationErrorCode.values()) {
            assertThat(messages.getProperty(code.getMessageKey())).as(code + " título").isNotBlank();
            assertThat(messages.getProperty(code.getMessageKey() + ".detail")).as(code + " detalhe").isNotBlank();
        }
    }
}
