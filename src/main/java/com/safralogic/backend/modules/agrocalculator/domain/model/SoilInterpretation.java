package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;

/** As classes de uma camada pelo manual da região, um item por atributo, na ordem do enum. */
public record SoilInterpretation(SoilRegion region, List<AttributeInterpretation> attributes) {

    public SoilInterpretation {
        attributes = List.copyOf(attributes);
    }
}
