package com.safralogic.backend.modules.inventory.application.service;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.inventory.application.exception.InventoryBusinessException;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.OperationInput;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryErrorCode;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemSavePort;
import com.safralogic.backend.modules.inventory.domain.port.OperationInputPort;
import com.safralogic.backend.modules.inventory.domain.port.StockMovementPort;
import com.safralogic.backend.modules.operation.application.event.OperationCompletedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Dá baixa nos insumos de uma operação que acabou de ser finalizada. Roda na transação da finalização.
 *
 * <p>
 * Trava os insumos em ordem crescente de id (duas finalizações com insumos em comum não se travam uma à outra) e
 * confere todos antes de lançar qualquer saída: se faltar saldo em algum, nada baixa e a finalização é recusada
 * com 422. Só consome o vínculo que ainda não baixou, então um segundo aviso da mesma finalização não baixa de novo.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConsumeOperationInputsService {

    private final OperationInputPort inputPort;
    private final FindInventoryItemService findItemService;
    private final InventoryItemSavePort itemSavePort;
    private final StockMovementPort movementPort;

    @Transactional
    public void execute(OperationCompletedEvent event) {
        List<OperationInput> pending = inputPort.findByOperationId(event.operationId()).stream()
                .filter(input -> !input.isConsumed())
                .sorted(Comparator.comparing(OperationInput::getItemId)).toList();
        if (pending.isEmpty()) {
            return;
        }

        List<InventoryItem> items = pending.stream()
                .map(input -> findItemService.executeForUpdate(input.getItemId(), event.userId())).toList();

        String missing = missingStock(pending, items);
        if (!missing.isEmpty()) {
            throw new InventoryBusinessException(InventoryErrorCode.INVENTORY_INSUFFICIENT_STOCK,
                    "Saldo insuficiente para finalizar a operação " + event.operationId() + ": " + missing);
        }

        for (int i = 0; i < pending.size(); i++) {
            OperationInput input = pending.get(i);
            InventoryItem item = items.get(i);
            StockMovement output = item.registerOutput(input.getQuantity(), event.date(), event.operationId(),
                    event.cycleId(), event.userId());
            itemSavePort.save(item);
            input.markConsumed(movementPort.save(output).getId());
            inputPort.save(input);
        }
        log.info("Baixa de estoque: operationId={}, insumos={}", event.operationId(), pending.size());
    }

    private static String missingStock(List<OperationInput> inputs, List<InventoryItem> items) {
        return java.util.stream.IntStream.range(0, inputs.size())
                .filter(i -> !items.get(i).covers(inputs.get(i).getQuantity()))
                .mapToObj(i -> items.get(i).getName() + " (faltam " + items.get(i).shortageFor(inputs.get(i).getQuantity())
                        + " " + items.get(i).getUnit() + ")")
                .collect(Collectors.joining("; "));
    }
}
