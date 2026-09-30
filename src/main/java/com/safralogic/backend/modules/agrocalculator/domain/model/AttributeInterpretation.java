package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationStatus;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretedAttribute;

/**
 * A classe de um atributo, com o nome que o manual usa ("Adequado" no Cerrado, "Bom" em MG),
 * a posição na escala dele e as premissas assumidas. Sem classe, value e unit ainda mostram o
 * número quando ele existe, e reason diz por quê.
 */
public record AttributeInterpretation(
        InterpretedAttribute attribute,
        InterpretationStatus status,
        BigDecimal value,
        InterpretationUnit unit,
        String className,
        /** Posição da classe na escala, a partir de 1. */
        Integer position,
        List<String> scale,
        String source,
        List<String> assumptions,
        String reason) {

    public AttributeInterpretation {
        scale = scale == null ? List.of() : List.copyOf(scale);
        assumptions = assumptions == null ? List.of() : List.copyOf(assumptions);
    }

    public static AttributeInterpretation available(InterpretedAttribute attribute, BigDecimal value,
            InterpretationTable table, List<String> assumptions) {
        int index = table.classify(value);
        return new AttributeInterpretation(attribute, InterpretationStatus.AVAILABLE, value, table.unit(),
                table.scale().get(index), index + 1, table.scale(), table.source(), assumptions, null);
    }

    public static AttributeInterpretation notAvailable(InterpretedAttribute attribute, BigDecimal value,
            InterpretationUnit unit, String reason) {
        return new AttributeInterpretation(attribute, InterpretationStatus.NOT_AVAILABLE, value, unit, null, null,
                List.of(), null, List.of(), reason);
    }
}
