package com.safralogic.backend.modules.inventory.api.dto.response;

import java.math.BigDecimal;

import com.safralogic.backend.modules.inventory.domain.enums.InventoryUnit;

import io.swagger.v3.oas.annotations.media.Schema;

public record OperationInputResponse(
        Long itemId,
        String itemName,
        InventoryUnit unit,
        BigDecimal quantity,
        @Schema(description = "Saldo de hoje do insumo") BigDecimal balance,
        @Schema(description = "O que falta para a baixa; zero quando o saldo cobre ou já baixou") BigDecimal shortage,
        @Schema(description = "Custo médio de hoje (estimativa) ou o custo que saiu de fato, se já baixou") BigDecimal unitCost,
        @Schema(description = "Quantidade vezes custo unitário, em R$") BigDecimal cost,
        @Schema(description = "A baixa já aconteceu (operação finalizada)") boolean consumed) {
}
