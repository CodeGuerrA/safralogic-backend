package com.safralogic.backend.modules.soilanalysis.domain.enums;

/**
 * Unidade em que o laudo imprime o teor, antes de qualquer normalização.
 * Guardar a unidade junto do valor é o que permite auditar a conversão depois.
 */
public enum ReportedUnit {
    CMOLC_DM3,
    MMOLC_DM3,
    MG_DM3
}
