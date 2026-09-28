package com.safralogic.backend.modules.agrocalculator.domain.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AluminumSaturationClass;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SodiumSaturationClass;
import com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicRounding;
import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationStep;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilFertilityIndices;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSampleSteps;

/**
 * Índices do complexo sortivo conforme o Manual de Métodos de Análise de Solo
 * (Embrapa Solos, 3a ed., 2017), Parte II, cap. 6.
 *
 * O arredondamento acontece só aqui, na saída (ABNT NBR 5891, via
 * AgronomicRounding): teores em duas casas e
 * percentuais em uma, como os laudos apresentam. As classes de m% e de PST
 * são derivadas do percentual já arredondado para que número e interpretação
 * nunca divirjam.
 */
public class SoilFertilityIndicesCalculator {

    private static final int CATION_SCALE = 2;
    private static final int PERCENTAGE_SCALE = 1;

    public SoilFertilityIndices calculate(SoilSample sample) {
        BigDecimal baseSaturation = round(sample.baseSaturation(), PERCENTAGE_SCALE);
        BigDecimal aluminumSaturation = round(sample.aluminumSaturation(), PERCENTAGE_SCALE);
        BigDecimal sodiumSaturation = round(sample.sodiumSaturation(), PERCENTAGE_SCALE);

        return new SoilFertilityIndices(
                round(sample.sumOfBases(), CATION_SCALE),
                round(sample.effectiveCec(), CATION_SCALE),
                round(sample.totalCec(), CATION_SCALE),
                baseSaturation,
                aluminumSaturation,
                AluminumSaturationClass.of(aluminumSaturation),
                sodiumSaturation,
                SodiumSaturationClass.of(sodiumSaturation),
                steps(sample),
                AgronomicMethod.SOIL_FERTILITY_INDICES);
    }

    /** Fita na ordem da conta: conversão (se mmolc), SB, t, T, V%, m% e PST. */
    private static List<CalculationStep> steps(SoilSample sample) {
        List<CalculationStep> steps = new ArrayList<>(SoilSampleSteps.conversion(sample));
        steps.add(SoilSampleSteps.sumOfBases(sample));
        steps.addAll(SoilSampleSteps.effectiveCec(sample));
        steps.add(SoilSampleSteps.totalCec(sample));
        steps.add(SoilSampleSteps.baseSaturation(sample, "Saturação por bases (V%)", "V%"));
        steps.addAll(SoilSampleSteps.aluminumSaturation(sample));
        steps.addAll(SoilSampleSteps.sodiumSaturation(sample));
        return List.copyOf(steps);
    }

    private static BigDecimal round(BigDecimal value, int scale) {
        return AgronomicRounding.round(value, scale);
    }
}
