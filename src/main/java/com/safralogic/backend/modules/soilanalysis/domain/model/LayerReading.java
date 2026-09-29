package com.safralogic.backend.modules.soilanalysis.domain.model;

import java.math.BigDecimal;

import com.safralogic.backend.modules.soilanalysis.domain.enums.LayerReadingUnit;

/**
 * Um teor como o laudo o imprime: o número exato e a unidade. Guardado ao lado
 * do valor canônico para a revisão mostrar "78 mg/dm³" sem reconverter — a
 * volta de 0,1995 cmolc/dm³ para mg/dm³ não dá o número impresso.
 */
public record LayerReading(BigDecimal value, LayerReadingUnit unit) {
}
