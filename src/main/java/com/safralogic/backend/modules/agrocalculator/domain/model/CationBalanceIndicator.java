package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.enums.CationBalanceClass;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationBalanceRange;

/**
 * Um indicador do balanço de cátions já arredondado, com a interpretação e a
 * faixa adequada que a produziu. A faixa viaja junto do valor para que a
 * resposta e o histórico sejam auditáveis sem consultar o enum.
 *
 * Valor e interpretação são nulos quando o divisor é zero; o motivo explica
 * ao agrônomo por que a relação não existe naquela amostra.
 */
public record CationBalanceIndicator(
        BigDecimal value,
        CationBalanceClass interpretation,
        BigDecimal adequateLowerBound,
        BigDecimal adequateUpperBound,
        String reason,
        /** Fonte da faixa que classificou o valor. */
        String reference) {

    public static CationBalanceIndicator of(BigDecimal roundedValue, CationBalanceRange range) {
        return new CationBalanceIndicator(
                roundedValue,
                range.classify(roundedValue),
                range.getLowerBound(),
                range.getUpperBound(),
                null,
                range.getReference());
    }

    public static CationBalanceIndicator undefined(CationBalanceRange range, String reason) {
        return new CationBalanceIndicator(
                null, null, range.getLowerBound(), range.getUpperBound(), reason, range.getReference());
    }
}
