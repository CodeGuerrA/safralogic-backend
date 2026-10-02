package com.safralogic.backend.modules.soilanalysis.domain.enums;

/**
 * Extrator com que o laboratório mediu o P ou o K (EXT-07). A classe de P depende dele —
 * 8 mg/dm³ é baixo em resina e médio em Mehlich-1 —, então o método nunca é presumido:
 * o laudo que não diz fica UNKNOWN. OTHER é o extrator que o laudo diz e não está na lista
 * (a UNISC imprime K por NH4Cl 1 mol/L): diferente de não saber.
 */
public enum NutrientExtractor {
    RESIN,
    MEHLICH_1,
    MEHLICH_3,
    BRAY_1,
    OTHER,
    UNKNOWN
}
