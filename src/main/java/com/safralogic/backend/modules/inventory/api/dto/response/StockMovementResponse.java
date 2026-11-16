package com.safralogic.backend.modules.inventory.api.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.safralogic.backend.modules.inventory.domain.enums.MovementType;

import io.swagger.v3.oas.annotations.media.Schema;

public record StockMovementResponse(
        Long id,
        Long itemId,
        MovementType type,
        @Schema(description = "Com sinal: entrada e estorno somam, saída subtrai") BigDecimal quantity,
        BigDecimal unitCost,
        @Schema(description = "Quantidade vezes custo unitário, com sinal, em R$") BigDecimal totalCost,
        LocalDate occurredOn,
        @Schema(nullable = true) Long operationId,
        @Schema(nullable = true, description = "No estorno, a saída que ele desfez") Long reversesMovementId,
        @Schema(nullable = true) String note,
        LocalDateTime createdAt) {
}
