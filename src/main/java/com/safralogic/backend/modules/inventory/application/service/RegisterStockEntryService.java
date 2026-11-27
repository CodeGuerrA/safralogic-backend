package com.safralogic.backend.modules.inventory.application.service;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDate;

import java.math.BigDecimal;
import java.time.LocalDate;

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

/** Registra uma compra: soma ao saldo e refaz o custo médio, com o insumo travado até o fim da transação. */
@Slf4j
@Service
@RequiredArgsConstructor
public class RegisterStockEntryService {

    private final FindInventoryItemService findService;
    private final InventoryItemSavePort savePort;
    private final StockMovementPort movementPort;

    public record Request(Long itemId, BigDecimal quantity, BigDecimal unitCost, LocalDate date, String note,
            String userId) {
    }

    @Transactional
    public StockMovement execute(Request request) {
        if (!InventoryItem.isValidEntryDate(request.date(), nowDate())) {
            throw new InventoryBusinessException(InventoryErrorCode.INVENTORY_FUTURE_DATE,
                    "A data da compra não pode ser futura: " + request.date());
        }
        InventoryItem item = findService.executeForUpdate(request.itemId(), request.userId());
        StockMovement movement = item.registerEntry(request.quantity(), request.unitCost(), request.date(),
                request.note(), request.userId());
        savePort.save(item);
        StockMovement saved = movementPort.save(movement);
        log.info("Entrada de estoque: itemId={}, movementId={}", item.getId(), saved.getId());
        return saved;
    }
}
