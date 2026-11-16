package com.safralogic.backend.modules.inventory.domain.entity;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Insumo previsto ou gasto numa operação. Enquanto a operação está pendente é só o plano (nada baixa); ao
 * finalizar, a saída é lançada e o vínculo guarda qual foi. Reabrir a operação devolve o vínculo ao plano.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperationInput {

    private Long id;
    private Long operationId;
    private Long itemId;
    private BigDecimal quantity;

    /** Nulo enquanto não baixou. É o que torna a baixa e o estorno idempotentes. */
    private Long outputMovementId;

    public boolean isConsumed() {
        return outputMovementId != null;
    }

    public void markConsumed(Long movementId) {
        this.outputMovementId = movementId;
    }

    public void release() {
        this.outputMovementId = null;
    }
}
