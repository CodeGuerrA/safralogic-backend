package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.enums.Nutrient;

/**
 * Uma dose do manual, em kg/ha: minimum = maximum quando o manual dá um número, e os dois
 * diferentes quando dá uma faixa ("10 a 20"). Sem dose, os dois são nulos e reason diz por quê.
 */
public record NutrientDose(Nutrient nutrient, String stage, BigDecimal minimum, BigDecimal maximum, String source,
        String note, String reason) {

    public static NutrientDose of(Nutrient nutrient, String stage, BigDecimal kilograms, String source, String note) {
        return new NutrientDose(nutrient, stage, kilograms, kilograms, source, note, null);
    }

    public static NutrientDose range(Nutrient nutrient, String stage, BigDecimal minimum, BigDecimal maximum,
            String source, String note) {
        return new NutrientDose(nutrient, stage, minimum, maximum, source, note, null);
    }

    public static NutrientDose none(Nutrient nutrient, String stage, String reason) {
        return new NutrientDose(nutrient, stage, null, null, null, null, reason);
    }
}
