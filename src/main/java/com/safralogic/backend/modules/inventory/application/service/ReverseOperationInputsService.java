package com.safralogic.backend.modules.inventory.application.service;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDate;

import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.OperationInput;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemFindPort;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemSavePort;
import com.safralogic.backend.modules.inventory.domain.port.OperationInputPort;
import com.safralogic.backend.modules.inventory.domain.port.StockMovementPort;
import com.safralogic.backend.modules.operation.application.event.OperationReopenedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Devolve ao estoque o que a finalização baixou, quando a operação é reaberta: cada saída ganha um estorno e o
 * vínculo volta a ser plano. A saída original continua no extrato. Roda na transação da reabertura.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReverseOperationInputsService {

    private final OperationInputPort inputPort;
    private final InventoryItemFindPort itemFindPort;
    private final InventoryItemSavePort itemSavePort;
    private final StockMovementPort movementPort;

    @Transactional
    public void execute(OperationReopenedEvent event) {
        List<OperationInput> consumed = inputPort.findByOperationId(event.operationId()).stream()
                .filter(OperationInput::isConsumed)
                .sorted(Comparator.comparing(OperationInput::getItemId)).toList();
        for (OperationInput input : consumed) {
            // Insumo tirado do cadastro depois da baixa: não há saldo a devolver, só o vínculo volta a plano.
            InventoryItem item = itemFindPort.lockByIdAndUserId(input.getItemId(), event.userId()).orElse(null);
            if (item != null) {
                StockMovement output = movementPort.findById(input.getOutputMovementId()).orElseThrow();
                StockMovement reversal = item.reverse(output, nowDate(), event.userId());
                itemSavePort.save(item);
                movementPort.save(reversal);
            }
            input.release();
            inputPort.save(input);
        }
        if (!consumed.isEmpty()) {
            log.info("Estorno de estoque: operationId={}, insumos={}", event.operationId(), consumed.size());
        }
    }
}
