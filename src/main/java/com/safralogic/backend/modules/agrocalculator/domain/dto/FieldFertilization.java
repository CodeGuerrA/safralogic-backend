package com.safralogic.backend.modules.agrocalculator.domain.dto;

import java.math.BigDecimal;
import java.util.List;

/** A adubação do manual da região para a camada do laudo do talhão e a produtividade esperada. */
public record FieldFertilization(SoilCalculationSource source, String manual, String cropLabel, List<Dose> doses,
        List<String> assumptions) {

    public FieldFertilization {
        doses = List.copyOf(doses);
        assumptions = List.copyOf(assumptions);
    }

    /** Dose em kg/ha: mínimo e máximo iguais quando o manual dá um número; sem dose, {@code reason} diz por quê. */
    public record Dose(String nutrient, String stage, BigDecimal minimum, BigDecimal maximum, String note,
            String reason) {
    }
}
