package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.FieldCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;

/** Adubação de uma cultura pelo manual da região (INT-03): as doses e o que se assumiu. */
public record FertilizationRecommendation(SoilRegion region, String manual, FieldCrop crop, List<NutrientDose> doses,
        List<String> assumptions) {

    public FertilizationRecommendation {
        doses = List.copyOf(doses);
        assumptions = List.copyOf(assumptions);
    }
}
