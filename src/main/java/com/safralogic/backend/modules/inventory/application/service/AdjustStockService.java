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
import com.safralogic.backend.modules.inventory.domain.port.StockMovementPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Leva o saldo ao valor contado no inventário, lançando a diferença com o motivo. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdjustStockService {

    private final FindInventoryItemService findService;
    private final InventoryItemSavePort savePort;
    private final StockMovementPort movementPort;

    /**
     * @param expectedBalance o saldo que quem pede viu e espera encontrar; nulo não confere. Se, com o insumo
     *                        travado, o saldo já é outro, nada é gravado.
     */
    public record Request(Long itemId, BigDecimal countedBalance, BigDecimal expectedBalance, String reason,
            String userId) {

        public Request(Long itemId, BigDecimal countedBalance, String reason, String userId) {
            this(itemId, countedBalance, null, reason, userId);
        }
    }

    @Transactional
    public StockMovement execute(Request request) {
        InventoryItem item = findService.executeForUpdate(request.itemId(), request.userId());
        if (request.expectedBalance() != null && !item.hasBalance(request.expectedBalance())) {
            throw new InventoryBusinessException(InventoryErrorCode.INVENTORY_BALANCE_CHANGED,
                    "O saldo mudou antes do ajuste: itemId=" + request.itemId());
        }
        StockMovement movement = item.adjustTo(request.countedBalance(), request.reason(), nowDate(),
                request.userId());
        savePort.save(item);
        StockMovement saved = movementPort.save(movement);
        log.info("Ajuste de estoque: itemId={}, movementId={}", item.getId(), saved.getId());
        return saved;
    }
}
