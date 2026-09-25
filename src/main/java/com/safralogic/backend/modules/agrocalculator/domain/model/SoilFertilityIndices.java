package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AluminumSaturationClass;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SodiumSaturationClass;

/**
 * Índices do complexo sortivo já arredondados para leitura do agrônomo.
 * effectiveCec, aluminumSaturation e aluminumSaturationClass são nulos quando
 * o laudo não traz o Al trocável separado; sodiumSaturation e sua classe,
 * quando o laudo não traz o sódio.
 */
public record SoilFertilityIndices(
        BigDecimal sumOfBases,
        BigDecimal effectiveCec,
        BigDecimal totalCec,
        BigDecimal baseSaturation,
        BigDecimal aluminumSaturation,
        AluminumSaturationClass aluminumSaturationClass,
        BigDecimal sodiumSaturation,
        SodiumSaturationClass sodiumSaturationClass,
        AgronomicMethod method) {
}
