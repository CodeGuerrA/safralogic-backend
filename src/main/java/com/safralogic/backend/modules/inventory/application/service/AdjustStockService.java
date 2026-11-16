package com.safralogic.backend.modules.inventory.application.service;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDate;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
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

    public record Request(Long itemId, BigDecimal countedBalance, String reason, String userId) {
    }

    @Transactional
    public StockMovement execute(Request request) {
        InventoryItem item = findService.executeForUpdate(request.itemId(), request.userId());
        StockMovement movement = item.adjustTo(request.countedBalance(), request.reason(), nowDate(),
                request.userId());
        savePort.save(item);
        StockMovement saved = movementPort.save(movement);
        log.info("Ajuste de estoque: itemId={}, movementId={}", item.getId(), saved.getId());
        return saved;
    }
}
