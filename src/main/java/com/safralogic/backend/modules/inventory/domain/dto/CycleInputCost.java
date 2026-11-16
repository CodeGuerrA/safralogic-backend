package com.safralogic.backend.modules.inventory.domain.dto;

import java.math.BigDecimal;

/** Custo dos insumos que as operações da safra gastaram, já descontados os estornos (R$). */
public record CycleInputCost(Long cycleId, BigDecimal totalCost) {
}
