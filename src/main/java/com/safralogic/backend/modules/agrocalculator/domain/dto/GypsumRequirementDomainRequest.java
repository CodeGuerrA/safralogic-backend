package com.safralogic.backend.modules.agrocalculator.domain.dto;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CropCycleType;
import com.safralogic.backend.modules.agrocalculator.domain.model.ProductPrice;

/**
 * Entrada da gessagem. Argila, saturação por alumínio e cálcio vêm da camada
 * subsuperficial amostrada (20-40 cm ou 40-60 cm): a Circular Técnica 32 (p. 13)
 * manda pedir a argila junto dessas amostras. Alumínio e cálcio são opcionais -
 * sem eles a indicação fica indefinida, nunca negativa.
 */
public record GypsumRequirementDomainRequest(
        BigDecimal clayContent,
        ClayUnit clayUnit,
        CropCycleType cropCycleType,
        BigDecimal subsurfaceAluminumSaturation,
        BigDecimal subsurfaceCalcium,
        CationUnit calciumUnit,
        BigDecimal areaHectares,
        /** Preço do gesso para o custo; nulo sem preço. */
        ProductPrice price) {

    public GypsumRequirementDomainRequest(BigDecimal clayContent, ClayUnit clayUnit, CropCycleType cropCycleType,
            BigDecimal subsurfaceAluminumSaturation, BigDecimal subsurfaceCalcium, CationUnit calciumUnit,
            BigDecimal areaHectares) {
        this(clayContent, clayUnit, cropCycleType, subsurfaceAluminumSaturation, subsurfaceCalcium, calciumUnit,
                areaHectares, null);
    }
}
