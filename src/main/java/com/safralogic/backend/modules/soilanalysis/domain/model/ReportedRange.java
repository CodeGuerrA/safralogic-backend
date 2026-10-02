package com.safralogic.backend.modules.soilanalysis.domain.model;

import java.math.BigDecimal;

import com.safralogic.backend.modules.soilanalysis.domain.enums.PlausibleRange;

/**
 * Faixa plausível de um atributo já na unidade em que o agrônomo digita: os
 * teores de carga (cátions e H+Al) em cmolc/dm3 ou mmolc/dm3; os demais na
 * unidade canônica da PlausibleRange.
 */
public record ReportedRange(PlausibleRange attribute, BigDecimal minimum, BigDecimal maximum) {
}
