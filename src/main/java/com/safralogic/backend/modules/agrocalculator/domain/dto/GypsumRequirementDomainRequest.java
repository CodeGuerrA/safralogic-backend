package com.safralogic.backend.modules.agrocalculator.domain.dto;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CropCycleType;

/**
 * Entrada da gessagem. Argila vem da camada arável; saturação por alumínio e
 * cálcio vêm da camada subsuperficial amostrada (20-40 cm ou 40-60 cm) e são
 * opcionais - sem eles a indicação fica indefinida, nunca negativa.
 */
public record GypsumRequirementDomainRequest(
        BigDecimal clayContent,
        ClayUnit clayUnit,
        CropCycleType cropCycleType,
        BigDecimal subsurfaceAluminumSaturation,
        BigDecimal subsurfaceCalcium,
        CationUnit calciumUnit,
        BigDecimal areaHectares) {
}
