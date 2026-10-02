package com.safralogic.backend.modules.agrocalculator.domain.enums;

/**
 * Cultura antecedente para o N do milho: o Manual RS/SC distingue leguminosa, consorciação ou
 * pousio e gramínea; a 5ª Aproximação desconta N depois de soja (leguminosa).
 */
public enum PreviousCrop {
    LEGUME,
    MIXED_OR_FALLOW,
    GRASS
}
