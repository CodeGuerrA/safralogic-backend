package com.safralogic.backend.modules.inventory.application.service;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.inventory.application.exception.InventoryBusinessException;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryErrorCode;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemSavePort;
import com.safralogic.backend.modules.inventory.domain.port.OperationInputPort;

import lombok.RequiredArgsConstructor;

/** Tira o insumo do cadastro (o extrato fica). Recusa se uma operação ainda planeja gastá-lo. */
@Service
@RequiredArgsConstructor
public class DeleteInventoryItemService {

    private final FindInventoryItemService findService;
    private final OperationInputPort operationInputPort;
    private final InventoryItemSavePort savePort;

    @Transactional
    public void execute(Long id, String userId) {
        InventoryItem item = findService.executeForUpdate(id, userId);
        if (operationInputPort.existsUnconsumedByItemId(id)) {
            throw new InventoryBusinessException(InventoryErrorCode.INVENTORY_ITEM_IN_USE,
                    "Insumo usado em operação ainda não finalizada: id=" + id);
        }
        item.deactivate(nowDateTime());
        savePort.save(item);
    }
}
