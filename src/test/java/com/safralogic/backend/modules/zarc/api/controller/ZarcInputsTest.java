package com.safralogic.backend.modules.zarc.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.zarc.application.exception.ZarcBusinessException;

class ZarcInputsTest {

    @Test
    @DisplayName("Manejo desconhecido: 400 e a mensagem (que vai para o log) não leva o texto recebido nem quebra de linha")
    void requiredManagement_unknown_messageDoesNotCarryTheRawValue() {
        String forged = "X\n2026-11-17T03:00:00.000Z INFO falso";

        assertThatThrownBy(() -> ZarcInputs.requiredManagement(forged))
                .isInstanceOfSatisfying(ZarcBusinessException.class, e -> {
                    assertThat(e.getMessage()).doesNotContain("X").doesNotContain("\n").doesNotContain("\r")
                            .doesNotContain("falso");
                    assertThat(e.getMessage()).isEqualTo("Manejo desconhecido");
                });
    }

    @Test
    @DisplayName("Manejo ausente em optionalManagement segue sendo 'não pedido'")
    void optionalManagement_null_isNotRequested() {
        assertThat(ZarcInputs.optionalManagement(null)).isNull();
    }
}
