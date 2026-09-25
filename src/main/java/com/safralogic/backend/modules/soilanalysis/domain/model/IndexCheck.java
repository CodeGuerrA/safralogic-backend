package com.safralogic.backend.modules.soilanalysis.domain.model;

import java.math.BigDecimal;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReconciledIndex;

/**
 * Conferência de um índice: o valor recalculado, o que o laudo imprimiu, a
 * diferença relativa em % e o veredito. O par calculado × declarado é o que o
 * agrônomo precisa ver para saber que coluna reler no laudo.
 *
 * divergencePct fica nula quando o declarado é zero (diferença relativa
 * indefinida); o status do m% não depende dela.
 */
public record IndexCheck(
        ReconciledIndex index,
        BigDecimal calculated,
        BigDecimal declared,
        BigDecimal divergencePct,
        ConsistencyStatus status) {

    public static IndexCheck notPossible(ReconciledIndex index, BigDecimal calculated,
            BigDecimal declared) {
        return new IndexCheck(index, calculated, declared, null, ConsistencyStatus.NOT_POSSIBLE);
    }
}
