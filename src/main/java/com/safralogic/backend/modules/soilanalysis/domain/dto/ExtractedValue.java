package com.safralogic.backend.modules.soilanalysis.domain.dto;

import java.math.BigDecimal;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ReportedUnit;

/**
 * Um teor de cátion como o laudo imprimiu: valor e unidade juntos, sem
 * conversão. A conversão acontece depois, na normalização.
 */
public record ExtractedValue(BigDecimal value, ReportedUnit unit) {
}
