package com.safralogic.backend.modules.inventory.application.facade;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.inventory.application.service.AdjustStockService;
import com.safralogic.backend.modules.inventory.application.service.CancelStockEntryService;
import com.safralogic.backend.modules.inventory.application.service.FindInventoryItemService;
import com.safralogic.backend.modules.inventory.application.service.RegisterStockEntryService;
import com.safralogic.backend.modules.inventory.domain.dto.StockChange;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;

import lombok.RequiredArgsConstructor;

/** Gravações de estoque para o assistente: usa os mesmos casos de uso da API e devolve o saldo que cada um deixou. */
@Component
@RequiredArgsConstructor
public class InventoryAssistantWriter implements StockWriter {

    private final RegisterStockEntryService entryService;
    private final AdjustStockService adjustService;
    private final CancelStockEntryService cancelService;
    private final FindInventoryItemService findService;

    @Override
    public StockChange registerStockEntry(Long itemId, BigDecimal quantity, BigDecimal unitCost, LocalDate date,
            String note, String userId) {
        StockMovement movement = entryService
                .execute(new RegisterStockEntryService.Request(itemId, quantity, unitCost, date, note, userId));
        return change(movement, itemId, userId);
    }

    @Override
    public StockChange adjustStockBalance(Long itemId, BigDecimal countedBalance, BigDecimal expectedBalance,
            String reason, String userId) {
        StockMovement movement = adjustService
                .execute(new AdjustStockService.Request(itemId, countedBalance, expectedBalance, reason, userId));
        return change(movement, itemId, userId);
    }

    @Override
    public StockChange cancelStockEntry(Long itemId, Long entryMovementId, BigDecimal expectedBalance, String userId) {
        return change(cancelService.execute(itemId, entryMovementId, expectedBalance, userId), itemId, userId);
    }

    private StockChange change(StockMovement movement, Long itemId, String userId) {
        return StockChange.of(movement, findService.execute(itemId, userId).getBalance());
    }
}
