package com.safralogic.backend.modules.soilanalysis.domain.enums;

/**
 * Resultado da conferência da camada: os valores lidos são plausíveis e os
 * índices recalculados batem com os que o próprio laboratório imprimiu?
 *
 * Na camada vale o mais grave: OUT_OF_RANGE > DIVERGENT > OK > NOT_POSSIBLE.
 * Na conferência de um índice (IndexCheck) só aparecem OK, DIVERGENT e
 * NOT_POSSIBLE.
 */
public enum ConsistencyStatus {
    /** Recalculado bate com o declarado, dentro da tolerância. */
    OK,
    /** Recalculado diverge do declarado: leitura suspeita. */
    DIVERGENT,
    /** O laudo não declara os índices, ou faltam teores para recalcular. */
    NOT_POSSIBLE,
    /** Algum valor lido está fora da faixa plausível (PlausibleRange): unidade ou coluna suspeita. */
    OUT_OF_RANGE;

    /**
     * Status da camada: valor impossível explica a divergência dos índices, então
     * prevalece sobre ela. Um lugar só para a leitura do laudo e para a revisão.
     */
    public static ConsistencyStatus ofLayer(ConsistencyStatus reconciliation, boolean anyOutOfRange) {
        return anyOutOfRange ? OUT_OF_RANGE : reconciliation;
    }
}
