package com.safralogic.backend.modules.field.domain.dto;

import java.math.BigDecimal;

/**
 * Domain Request para atualizar um Field (Talhão).
 */
public record UpdateFieldDomainRequest(
                Long id,
                String identification,
                BigDecimal area,
                String currentCrop,
                String soilType,
                String userId) {
}
