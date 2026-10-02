package com.safralogic.backend.modules.soilanalysis.domain.enums;

/**
 * Unidade em que o laudo imprime um teor editável da camada, na revisão
 * (EXT-08): as de carga para cátions e H+Al, as de argila para a argila.
 * Quais valem para cada campo é regra do LayerReadingConverter.
 */
public enum LayerReadingUnit {
    CMOLC_DM3,
    MMOLC_DM3,
    MG_DM3,
    PERCENT,
    G_KG
}
