package com.safralogic.backend.modules.agrocalculator.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Atributos do laudo que recebem classe de interpretação (INT-01). P, MO, S e micronutrientes
 * entraram com a EXT-07, que trouxe o extrator do P e a unidade da MO.
 */
@Getter
@RequiredArgsConstructor
public enum InterpretedAttribute {

    CALCIUM("Cálcio (Ca)"),
    MAGNESIUM("Magnésio (Mg)"),
    POTASSIUM("Potássio (K)"),
    BASE_SATURATION("Saturação por bases (V%)"),
    ALUMINUM_SATURATION("Saturação por alumínio (m%)"),
    // Depois da EXT-07, que trouxe o extrator do P e a unidade da MO.
    PHOSPHORUS("Fósforo (P)"),
    ORGANIC_MATTER("Matéria orgânica (MO)"),
    SULFUR("Enxofre (S)"),
    BORON("Boro (B)"),
    COPPER("Cobre (Cu)"),
    IRON("Ferro (Fe)"),
    MANGANESE("Manganês (Mn)"),
    ZINC("Zinco (Zn)");

    private final String label;
}
