package com.safralogic.backend.modules.inventory.application.service;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDate;

import java.math.BigDecimal;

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

/**
 * Cancela uma compra: trava o insumo, confere sobre ele o saldo que se espera e lança o estorno, tudo na mesma
 * transação. O lançamento original fica no extrato.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CancelStockEntryService {

    private final FindInventoryItemService findService;
    private final InventoryItemSavePort savePort;
    private final StockMovementFindPort movementFinder;
    private final StockMovementSavePort movementSaver;

    @Transactional
    public StockMovement execute(Long itemId, Long entryMovementId, BigDecimal expectedBalance, String userId) {
        InventoryItem item = findService.executeForUpdate(itemId, userId);
        // Com o insumo travado: o Desfazer só vale sobre o saldo que a compra deixou, senão apagaria outro lançamento.
        if (!item.hasBalance(expectedBalance)) {
            throw new InventoryBusinessException(InventoryErrorCode.INVENTORY_BALANCE_CHANGED,
                    "O saldo mudou antes do cancelamento: itemId=" + itemId);
        }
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
