package com.safralogic.backend.modules.cycle.domain.dto;

import java.math.BigDecimal;

/** Colheita da safra: sacas de 60 kg do romaneio, área colhida (nula = o talhão todo) e preço da saca. */
public record RecordHarvestDomainRequest(Long cycleId, BigDecimal harvestedBags, BigDecimal harvestedAreaHectares,
        BigDecimal salePricePerBag) {
}
