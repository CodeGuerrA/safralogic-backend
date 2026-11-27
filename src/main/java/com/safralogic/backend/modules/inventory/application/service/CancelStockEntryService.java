package com.safralogic.backend.modules.inventory.application.service;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.inventory.application.exception.InventoryBusinessException;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryErrorCode;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemSavePort;
import com.safralogic.backend.modules.inventory.domain.port.StockMovementFindPort;
import com.safralogic.backend.modules.inventory.domain.port.StockMovementSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Cancela uma compra: lança o estorno dela, com o insumo travado até o fim da transação. O lançamento original fica no extrato. */
@Slf4j
@Service
@RequiredArgsConstructor
public class CancelStockEntryService {

    private final FindInventoryItemService findService;
    private final InventoryItemSavePort savePort;
    private final StockMovementFindPort movementFinder;
    private final StockMovementSavePort movementSaver;

    @Transactional
    public StockMovement execute(Long itemId, Long entryMovementId, String userId) {
        InventoryItem item = findService.executeForUpdate(itemId, userId);
        // A compra é do insumo do usuário; um lançamento de outro insumo responde como "não encontrado".
        StockMovement entry = movementFinder.findById(entryMovementId)
                .filter(movement -> itemId.equals(movement.getItemId()))
                .orElseThrow(() -> new InventoryBusinessException(InventoryErrorCode.INVENTORY_ITEM_NOT_FOUND,
                        "Lançamento não encontrado: id=" + entryMovementId));
        StockMovement reversal = item.cancelEntry(entry, nowDate(), userId);
        savePort.save(item);
        StockMovement saved = movementSaver.save(reversal);
        log.info("Compra cancelada: itemId={}, movementId={}", itemId, saved.getId());
        return saved;
    }
}
