package com.safralogic.backend.modules.inventory.application.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.inventory.domain.dto.OperationInputLine;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.OperationInput;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemFindPort;
import com.safralogic.backend.modules.inventory.domain.port.OperationInputPort;
import com.safralogic.backend.modules.inventory.domain.port.StockMovementPort;

import lombok.RequiredArgsConstructor;

/**
 * Os insumos usados numa operação, com o saldo de hoje e o que falta: é o que a tela mostra ao planejar e
 * antes de finalizar ("o que vai baixar"). Depois da baixa, a linha mostra o custo que saiu de fato.
 */
@Service
@RequiredArgsConstructor
public class ListOperationInputsService {

    private static final String REMOVED_ITEM_NAME = "Insumo removido do estoque";

    private final InventoryAccessGuard accessGuard;
    private final OperationInputPort inputPort;
    private final InventoryItemFindPort itemFindPort;
    private final StockMovementPort movementPort;

    @Transactional(readOnly = true)
    public List<OperationInputLine> execute(Long operationId, String userId) {
        accessGuard.requireOwnedOperation(operationId, userId);
        return linesOf(operationId, userId);
    }

    /** Sem conferir a posse: para quem já conferiu (a troca da lista). */
    List<OperationInputLine> linesOf(Long operationId, String userId) {
        return inputPort.findByOperationId(operationId).stream().map(input -> toLine(input, userId)).toList();
    }

    private OperationInputLine toLine(OperationInput input, String userId) {
        InventoryItem item = itemFindPort.findByIdAndUserId(input.getItemId(), userId).orElse(null);
        BigDecimal quantity = input.getQuantity();
        if (input.isConsumed()) {
            StockMovement output = movementPort.findById(input.getOutputMovementId()).orElseThrow();
            return new OperationInputLine(input.getItemId(), item == null ? REMOVED_ITEM_NAME : item.getName(),
                    item == null ? null : item.getUnit(), quantity, item == null ? null : item.getBalance(),
                    BigDecimal.ZERO, output.getUnitCost(), output.getTotalCost().negate(), true);
        }
        BigDecimal unitCost = item.getAverageCost();
        return new OperationInputLine(input.getItemId(), item.getName(), item.getUnit(), quantity, item.getBalance(),
                item.shortageFor(quantity), unitCost, quantity.multiply(unitCost).setScale(2, RoundingMode.HALF_EVEN),
                false);
    }
}
