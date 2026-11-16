package com.safralogic.backend.modules.inventory.domain.dto;

/** Filtros da lista de insumos; todos opcionais. */
public record ItemSearch(Long farmId, String name, boolean belowMinimumOnly) {
}
