package com.safralogic.backend.modules.soilanalysis.domain.enums;

/**
 * Índices que o laudo imprime e o sistema recalcula a partir dos teores
 * lidos. Cada um é conferido em separado para apontar ao agrônomo qual
 * coluna do laudo está suspeita.
 */
public enum ReconciledIndex {
    SUM_OF_BASES,
    TOTAL_CEC,
    BASE_SATURATION,
    ALUMINUM_SATURATION
}
