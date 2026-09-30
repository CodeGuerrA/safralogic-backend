package com.safralogic.backend.modules.agrocalculator.domain.service.interpretation;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.model.SoilExtendedContents;

/**
 * O que a escolha da tabela precisa além do teor: se a camada é de subsolo (começa em 20 cm
 * ou mais), a CTC a pH 7 (nula quando falta teor para calculá-la), a cultura do talhão e o que
 * a EXT-07 trouxe (argila, extratores, P, S e o S da camada de 20-40 cm).
 */
public record InterpretationContext(boolean subsoil, BigDecimal totalCec, String crop,
        SoilExtendedContents extended) {

    public InterpretationContext(boolean subsoil, BigDecimal totalCec, String crop) {
        this(subsoil, totalCec, crop, SoilExtendedContents.NONE);
    }
}
