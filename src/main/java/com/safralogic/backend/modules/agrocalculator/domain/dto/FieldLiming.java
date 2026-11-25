package com.safralogic.backend.modules.agrocalculator.domain.dto;

import java.math.BigDecimal;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;

/** A necessidade de calagem do talhão, para calcário de PRNT 100% aplicado a 0-20 cm em área total. */
public record FieldLiming(SoilCalculationSource source, AgronomicMethod method, BigDecimal dosePerHectareTons,
        BigDecimal totalTons, BigDecimal areaHectares, List<LabeledAmount> inputs, List<String> warnings) {

    public FieldLiming {
        inputs = List.copyOf(inputs);
        warnings = List.copyOf(warnings);
    }
}
