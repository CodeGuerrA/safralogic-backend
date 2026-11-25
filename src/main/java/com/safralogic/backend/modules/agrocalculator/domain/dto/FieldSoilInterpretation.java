package com.safralogic.backend.modules.agrocalculator.domain.dto;

import java.math.BigDecimal;
import java.util.List;

/** As classes de fertilidade da camada do laudo do talhão, pelo manual da região. */
public record FieldSoilInterpretation(SoilCalculationSource source, String manual, List<AttributeClass> attributes) {

    public FieldSoilInterpretation {
        attributes = List.copyOf(attributes);
    }

    /** Um atributo com a classe do manual; sem classe, {@code reason} diz por quê. */
    public record AttributeClass(String label, BigDecimal value, String unit, String className, String reason) {
    }
}
