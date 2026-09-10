package com.safralogic.backend.modules.soilanalysis.domain.enums;

/**
 * Resultado da reconferência: os índices recalculados a partir dos teores
 * lidos batem com os que o próprio laboratório imprimiu?
 */
public enum ConsistencyStatus {
    /** Recalculado bate com o declarado, dentro da tolerância. */
    OK,
    /** Recalculado diverge do declarado: leitura suspeita. */
    DIVERGENT,
    /** O laudo não declara os índices, ou faltam teores para recalcular. */
    NOT_POSSIBLE
}
