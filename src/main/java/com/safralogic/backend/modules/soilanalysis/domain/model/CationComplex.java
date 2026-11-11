package com.safralogic.backend.modules.soilanalysis.domain.model;

import java.math.BigDecimal;

/**
 * Índices do complexo sortivo recalculados dos teores lidos, em precisão plena e cmolc/dm3. Os que
 * dependem de um teor ou de um divisor que pode faltar são nulos: V% com T zero, m% e CTC efetiva
 * sem alumínio.
 */
public record CationComplex(
        BigDecimal sumOfBases,
        BigDecimal effectiveCec,
        BigDecimal totalCec,
        BigDecimal baseSaturation,
        BigDecimal aluminumSaturation) {
}
