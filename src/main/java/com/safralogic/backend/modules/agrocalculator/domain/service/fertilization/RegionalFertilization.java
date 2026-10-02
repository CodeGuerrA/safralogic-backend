package com.safralogic.backend.modules.agrocalculator.domain.service.fertilization;

import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.model.NutrientDose;

/**
 * As tabelas de adubação de um manual regional (Strategy, como a interpretação da INT-01): cada
 * manual monta a dose de outro jeito — por cultivo no RS e SC, por fórmula de N no Cerrado, por
 * faixa de produtividade em MG e SP.
 */
public interface RegionalFertilization {

    List<NutrientDose> soybean(FertilizationContext context, List<String> assumptions);

    List<NutrientDose> corn(FertilizationContext context, List<String> assumptions);
}
