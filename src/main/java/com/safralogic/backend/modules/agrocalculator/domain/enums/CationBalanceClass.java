package com.safralogic.backend.modules.agrocalculator.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Posição de uma relação ou participação de cátion em relação à faixa
 * adequada da fonte. Três classes, e não as quatro ou cinco da tabela de
 * origem, porque o que o agrônomo decide é "corrigir para cima", "manter" ou
 * "corrigir para baixo".
 */
@Getter
@RequiredArgsConstructor
public enum CationBalanceClass {

    BELOW_RANGE("Abaixo da faixa adequada"),
    ADEQUATE("Dentro da faixa adequada"),
    ABOVE_RANGE("Acima da faixa adequada");

    private final String description;
}
