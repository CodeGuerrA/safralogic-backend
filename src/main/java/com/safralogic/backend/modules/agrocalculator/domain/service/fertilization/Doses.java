package com.safralogic.backend.modules.agrocalculator.domain.service.fertilization;

import java.math.BigDecimal;

/** Contas pequenas que as tabelas de adubação repetem. */
final class Doses {

    private Doses() {
    }

    static BigDecimal kg(int value) {
        return BigDecimal.valueOf(value);
    }

    /** Quanto a produtividade esperada passa da de referência, em t/ha (zero quando não passa). */
    static BigDecimal tonsAbove(BigDecimal expectedYield, String reference) {
        BigDecimal extra = expectedYield.subtract(new BigDecimal(reference));
        return extra.signum() > 0 ? extra : BigDecimal.ZERO;
    }

    /**
     * Faixa de produtividade pelo teto (o limite comum fica na faixa de baixo: "4-6" e "6-8" põem 6
     * na primeira); -1 abaixo do piso ou acima do último teto.
     */
    static int band(BigDecimal expectedYield, String floor, String... ceilings) {
        if (expectedYield.compareTo(new BigDecimal(floor)) < 0) {
            return -1;
        }
        for (int index = 0; index < ceilings.length; index++) {
            if (expectedYield.compareTo(new BigDecimal(ceilings[index])) <= 0) {
                return index;
            }
        }
        return -1;
    }

    static String decimal(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
