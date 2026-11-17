package com.safralogic.backend.modules.zarc.infrastructure.scheduler;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ZarcImportPropertiesTest {

    private static ZarcImportProperties with(List<String> safras) {
        return new ZarcImportProperties(safras, false, false);
    }

    @Test
    @DisplayName("Lista de safras ausente ou só com texto em branco vale como vazia (descoberta automática)")
    void constructor_emptySeasons_valeComoDiscoveryAutomatica() {
        assertEquals(List.of(), with(null).safras());
        assertEquals(List.of(), with(Arrays.asList("", "  ", null)).safras());
    }

    @Test
    @DisplayName("Lista preenchida fica como lista fixa, sem espaços")
    void constructor_fixedList_mantemASemEspacos() {
        assertEquals(List.of("2026/2027", "PERENE"), with(List.of(" 2026/2027 ", "PERENE")).safras());
    }
}
