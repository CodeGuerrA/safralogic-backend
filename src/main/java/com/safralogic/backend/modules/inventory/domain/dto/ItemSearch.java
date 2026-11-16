package com.safralogic.backend.modules.inventory.domain.dto;

import java.util.Collection;

/**
 * Filtros da lista de insumos; todos opcionais. {@code farmIds} restringe às fazendas dadas (as ativas do
 * usuário); nulo não restringe.
 */
public record ItemSearch(Long farmId, String name, boolean belowMinimumOnly, Collection<Long> farmIds) {

    public ItemSearch(Long farmId, String name, boolean belowMinimumOnly) {
        this(farmId, name, belowMinimumOnly, null);
    }
}
