package com.safralogic.backend.modules.soilanalysis.domain.dto;

import java.math.BigDecimal;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ClayReportedUnit;

/** Argila como o laudo imprimiu: % ou g/kg, nunca unidade de cátion. */
public record ExtractedClay(BigDecimal value, ClayReportedUnit unit) {
}
