package com.safralogic.backend.modules.agrocalculator.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Atributos do laudo que recebem classe de interpretação (INT-01, parcial). P, MO, S e
 * micronutrientes entram depois da EXT-07, que traz o método e a unidade de cada um.
 */
@Getter
@RequiredArgsConstructor
public enum InterpretedAttribute {

    CALCIUM("Cálcio (Ca)"),
    MAGNESIUM("Magnésio (Mg)"),
    POTASSIUM("Potássio (K)"),
    BASE_SATURATION("Saturação por bases (V%)"),
    ALUMINUM_SATURATION("Saturação por alumínio (m%)");

    private final String label;
}
