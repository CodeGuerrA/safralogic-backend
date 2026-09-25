package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Regra única de arredondamento dos resultados agronômicos: ABNT NBR 5891
 * (regras de arredondamento na numeração decimal). Abaixo de 5 mantém, acima
 * sobe, e 5 seguido só de zeros vai para o algarismo par (4,850 → 4,8;
 * 4,750 → 4,8) — o HALF_EVEN do Java.
 *
 * Existe como fonte única porque as calculadoras divergiam: a da SMP usava
 * HALF_EVEN e as demais HALF_UP, e o mesmo número podia sair diferente
 * conforme a tela. Arredonda-se só na saída; as contas correm em precisão
 * plena.
 */
public final class AgronomicRounding {

    public static final RoundingMode MODE = RoundingMode.HALF_EVEN;

    private AgronomicRounding() {
    }

    public static BigDecimal round(BigDecimal value, int scale) {
        return value == null ? null : value.setScale(scale, MODE);
    }
}
