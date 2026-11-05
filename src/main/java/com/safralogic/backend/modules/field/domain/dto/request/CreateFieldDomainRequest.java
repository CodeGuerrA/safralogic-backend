package com.safralogic.backend.modules.field.domain.dto.request;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Domain Request para criar um Field (Talhão).
 */
public record CreateFieldDomainRequest(
                Long farmId,
                String identification,
                BigDecimal area,
                String currentCrop,
                String soilType,
                String userId,
                UUID clientRequestId) {

        /** Criação sem identificador de envio (cliente web). */
        public CreateFieldDomainRequest(Long farmId, String identification, BigDecimal area, String currentCrop,
                        String soilType, String userId) {
                this(farmId, identification, area, currentCrop, soilType, userId, null);
        }
}
