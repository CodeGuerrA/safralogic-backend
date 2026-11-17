package com.safralogic.backend.modules.zarc.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.zarc.domain.model.RiskLevel;

class RiskDigitsTest {

    @Test
    @DisplayName("Os 36 riscos viram 36 dígitos (0, 2, 3, 4) e voltam iguais")
    void storeRisks_36Risks_voltamIguaisNoParseRisks() {
        List<RiskLevel> risks = new ArrayList<>();
        for (int i = 0; i < 36; i++) {
            risks.add(RiskLevel.values()[i % 4]);
        }

        String digits = JdbcZarcWindowAdapter.storeRisks(risks);

        assertEquals(36, digits.length());
        assertEquals("023402340234023402340234023402340234", digits);
        assertEquals(risks, JdbcZarcWindowAdapter.parseRisks(digits));
    }
}
