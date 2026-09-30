package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ReportedExtractor;

/**
 * O que a camada traz além dos teores de troca (EXT-07), para interpretar P, MO, S e
 * micronutrientes. P, S e micros em mg/dm³; MO como impressa, com a unidade. subsoilSulfur é o
 * S da camada de 20-40 cm do mesmo ponto, que o Cerrado usa na média com a de 0-20.
 */
public record SoilExtendedContents(
        BigDecimal clayPercent,
        BigDecimal phosphorus,
        ReportedExtractor phosphorusMethod,
        ReportedExtractor potassiumMethod,
        BigDecimal organicMatter,
        InterpretationUnit organicMatterUnit,
        BigDecimal sulfur,
        BigDecimal subsoilSulfur,
        BigDecimal boron,
        BigDecimal copper,
        BigDecimal iron,
        BigDecimal manganese,
        BigDecimal zinc) {

    /** Camada lida antes da EXT-07, ou sem nada disso. */
    public static final SoilExtendedContents NONE =
            new SoilExtendedContents(null, null, null, null, null, null, null, null, null, null, null, null, null);
}
