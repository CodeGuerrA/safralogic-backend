package com.safralogic.backend.modules.zarc.domain.model;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ZarcFieldProfileTest {

    @ParameterizedTest
    @ValueSource(ints = { 1, 2, 3, 4 })
    @DisplayName("NM de 1 a 4 vale")
    void constructor_levelsDe1A4_aceita(int level) {
        assertDoesNotThrow(() -> new ZarcFieldProfile(PlantingManagement.SEQUEIRO, level));
    }

    @ParameterizedTest
    @ValueSource(ints = { -1, 0, 5, 40 })
    @DisplayName("NM fora de 1 a 4 é recusado pelo domínio")
    void constructor_levelForaDe1A4_lancaIllegalArgumentException(int level) {
        assertThrows(IllegalArgumentException.class, () -> new ZarcFieldProfile(PlantingManagement.IRRIGADO, level));
    }

    @Test
    @DisplayName("NM é opcional, mas o manejo não")
    void constructor_semLevelOuSemManagement_aceitaLevelNuloEExigeManagement() {
        assertDoesNotThrow(() -> new ZarcFieldProfile(PlantingManagement.SEQUEIRO, null));
        assertThrows(NullPointerException.class, () -> new ZarcFieldProfile(null, 2));
        assertTrue(ZarcFieldProfile.isValidLevel(null));
        assertFalse(ZarcFieldProfile.isValidLevel(5));
    }
}
