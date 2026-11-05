package com.safralogic.backend.modules.cycle.domain.dto;

import java.time.LocalDate;
import java.util.UUID;

public record CreateCycleDomainRequest(
                Long fieldId,
                String userId,
                UUID clientRequestId,
                LocalDate startedOn) {

        /** Início de safra sem chave de envio e sem data do campo (cliente web): vale o dia do envio. */
        public CreateCycleDomainRequest(Long fieldId) {
                this(fieldId, null, null, null);
        }
}
