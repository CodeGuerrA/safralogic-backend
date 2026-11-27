package com.safralogic.backend.modules.inventory.domain.dto;

import java.math.BigDecimal;

import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.enums.InputCategory;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryUnit;

/** O insumo como o assistente o enxerga, sem a entidade: nome, unidade, saldo e custo médio de hoje. */
public record StockItemView(Long itemId, Long farmId, String name, InputCategory category, InventoryUnit unit,
        BigDecimal balance, BigDecimal averageCost) {

    public static StockItemView of(InventoryItem item) {
        return new StockItemView(item.getId(), item.getFarmId(), item.getName(), item.getCategory(), item.getUnit(),
                item.getBalance(), item.getAverageCost());
    }
}
