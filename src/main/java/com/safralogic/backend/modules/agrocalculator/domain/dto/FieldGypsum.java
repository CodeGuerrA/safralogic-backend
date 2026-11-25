package com.safralogic.backend.modules.agrocalculator.domain.dto;

import java.math.BigDecimal;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.GypsumRecommendation;

/**
 * A gessagem do talhão pela camada subsuperficial do laudo; a dose é sempre calculada, a indicação pode ficar
 * indefinida.
 */
public record FieldGypsum(SoilCalculationSource source, AgronomicMethod method, GypsumRecommendation recommendation,
        String recommendationReason, BigDecimal dosePerHectareKg, BigDecimal totalKg, BigDecimal areaHectares,
        List<LabeledAmount> inputs, List<String> warnings) {

    public FieldGypsum {
        inputs = List.copyOf(inputs);
        warnings = List.copyOf(warnings);
    }
}
