package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.enums.PreviousCrop;

/** Um dos 3 últimos cultivos, para o N suprido pelo solo no Cerrado: sacos de 60 kg por hectare. */
public record CropHistoryEntry(PreviousCrop type, BigDecimal sacksPerHectare, int yearsAgo) {
}
