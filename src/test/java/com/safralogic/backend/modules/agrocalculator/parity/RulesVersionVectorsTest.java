package com.safralogic.backend.modules.agrocalculator.parity;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicRules;

/** Grava a versão das regras do servidor, para o app conferir que carrega a mesma. */
class RulesVersionVectorsTest {

    @Test
    void writeVectors() throws IOException {
        assertThat(AgronomicRules.RULES_VERSION).isNotBlank();
        ParityVectors.write("rules_version.json", Map.of("rulesVersion", AgronomicRules.RULES_VERSION));
    }
}
