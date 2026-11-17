package com.safralogic.backend.modules.zarc.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DecendioTest {

    @ParameterizedTest(name = "{0} é o decêndio {1}")
    @CsvSource({
            "2026-01-01, 1", "2026-01-10, 1", "2026-01-11, 2", "2026-01-20, 2", "2026-01-21, 3", "2026-01-31, 3",
            "2026-02-01, 4", "2026-02-28, 6", "2028-02-29, 6", "2026-03-10, 7", "2026-10-15, 29", "2026-11-25, 33",
            "2026-12-21, 36", "2026-12-31, 36" })
    @DisplayName("Convenção: dec1 = 1 a 10/jan, dec2 = 11 a 20, dec3 = 21 ao fim do mês (31 entra no terceiro)")
    void of_dateDeCadaMes_retornaODecendioDaConvention(LocalDate date, int expected) {
        assertEquals(expected, Decendio.of(date));
    }
}
