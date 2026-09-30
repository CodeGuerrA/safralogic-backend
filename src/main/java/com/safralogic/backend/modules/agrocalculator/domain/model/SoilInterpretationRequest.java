package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;
import java.util.Map;

import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretedAttribute;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;

/**
 * Uma camada do laudo para interpretar. Teores em cmolc/dm3, como a camada guarda; ausentes
 * ficam nulos. depthFromCm nulo quando o laudo não informa a profundidade; crop é o texto do
 * cadastro do talhão, nulo quando não se sabe o talhão ou a cultura.
 */
public record SoilInterpretationRequest(
        SoilRegion region,
        Integer depthFromCm,
        String crop,
        BigDecimal calcium,
        BigDecimal magnesium,
        BigDecimal potassium,
        BigDecimal sodium,
        BigDecimal aluminum,
        BigDecimal potentialAcidity,
        Map<InterpretedAttribute, PrintedContent> printed,
        SoilExtendedContents extended) {

    public SoilInterpretationRequest {
        printed = printed == null ? Map.of() : Map.copyOf(printed);
        extended = extended == null ? SoilExtendedContents.NONE : extended;
    }

    /** Só os teores de troca: a camada lida antes da EXT-07. */
    public SoilInterpretationRequest(SoilRegion region, Integer depthFromCm, String crop, BigDecimal calcium,
            BigDecimal magnesium, BigDecimal potassium, BigDecimal sodium, BigDecimal aluminum,
            BigDecimal potentialAcidity, Map<InterpretedAttribute, PrintedContent> printed) {
        this(region, depthFromCm, crop, calcium, magnesium, potassium, sodium, aluminum, potentialAcidity, printed,
                SoilExtendedContents.NONE);
    }
}
