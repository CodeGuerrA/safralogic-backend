package com.safralogic.backend.modules.agrocalculator.domain.enums;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Culturas com limite próprio de saturação por alumínio para o gesso no Boletim
 * 100 (RAIJ et al., IAC, 2. ed., 1996). O cálcio (abaixo de 4 mmolc/dm3) e a dose
 * (6 x argila em g/kg) são os mesmos em todas.
 *
 * Café e alfafa: "saturação de alumínio acima de 50%"; cana: "acima de 40%"; as
 * demais seguem o texto geral do item 6.4, também 40%.
 */
@Getter
@RequiredArgsConstructor
public enum Boletim100GypsumCrop {

    GENERAL("Demais culturas (critério geral)", new BigDecimal("40")),
    SUGARCANE("Cana-de-açúcar", new BigDecimal("40")),
    COFFEE("Café", new BigDecimal("50")),
    ALFALFA_GROUP_I_LEGUMES("Alfafa e leguminosas forrageiras do Grupo I", new BigDecimal("50"));

    private final String label;
    /** Saturação por Al da camada de 20-40 cm acima da qual o gesso é indicado, %. */
    private final BigDecimal maxAluminumSaturation;
}
