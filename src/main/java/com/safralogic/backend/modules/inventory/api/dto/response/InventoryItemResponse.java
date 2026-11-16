package com.safralogic.backend.modules.inventory.api.dto.response;

import java.math.BigDecimal;

import com.safralogic.backend.modules.inventory.domain.enums.InputCategory;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryUnit;
import com.safralogic.backend.modules.inventory.domain.enums.StockStatus;

import io.swagger.v3.oas.annotations.media.Schema;

public record InventoryItemResponse(
        Long id,
        Long farmId,
        String name,
        InputCategory category,
        InventoryUnit unit,
        @Schema(description = "Saldo de hoje, na unidade do insumo") BigDecimal balance,
        @Schema(description = "Custo médio ponderado de cada unidade, em R$") BigDecimal averageCost,
        @Schema(description = "Saldo vezes custo médio, em R$") BigDecimal stockValue,
        @Schema(nullable = true) BigDecimal minimumBalance,
        @Schema(description = "OK, BELOW_MINIMUM (abaixo do mínimo) ou OUT_OF_STOCK (sem saldo)") StockStatus status) {
}
