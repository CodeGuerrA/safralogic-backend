package com.safralogic.backend.modules.visit.domain.dto;

import java.time.Instant;

/** @param finishedAt instante de término no relógio do aparelho (opcional); sem ele vale a hora do envio. */
public record FinalizeVisitDomainRequest(Long visitId, Instant finishedAt) {

    public FinalizeVisitDomainRequest(Long visitId) {
        this(visitId, null);
    }
}
