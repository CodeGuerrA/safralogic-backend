package com.safralogic.backend.modules.agrocalculator.domain.dto;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.enums.Boletim100GypsumCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ClayUnit;

/**
 * Entrada do gesso pelo Boletim 100 (SP). Argila, saturação por alumínio e cálcio
 * vêm da amostra de 20-40 cm. A cultura só muda o limite de alumínio; nula vale o
 * critério geral. Alumínio e cálcio são opcionais - sem eles a indicação fica
 * indeterminada, nunca negativa.
 */
public record Boletim100GypsumDomainRequest(
        BigDecimal clayContent,
        ClayUnit clayUnit,
        Boletim100GypsumCrop crop,
        BigDecimal subsurfaceAluminumSaturation,
        BigDecimal subsurfaceCalcium,
        CationUnit calciumUnit,
        BigDecimal areaHectares) {
}
