package com.safralogic.backend.modules.agrocalculator.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Nutriente de uma dose de adubação (INT-03), na forma em que os manuais recomendam. */
@Getter
@RequiredArgsConstructor
public enum Nutrient {
    N("N"),
    P2O5("P₂O₅"),
    K2O("K₂O"),
    S("S");

    private final String label;
}
