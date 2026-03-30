package com.safralogic.backend.modules.field.domain.dto.request;

import java.math.BigDecimal;

/**
 * Domain Request para criar um Field (Talhão).
 */
public record CreateFieldDomainRequest(
                Long farmId,
                String identification,
                BigDecimal area,
                String currentCrop,
                String soilType,
                String userId) {
}
