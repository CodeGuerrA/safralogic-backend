package com.safralogic.backend.modules.inventory.application.facade;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.inventory.application.service.AdjustStockService;
import com.safralogic.backend.modules.inventory.application.service.CreateInventoryItemService;
import com.safralogic.backend.modules.inventory.application.service.DeleteInventoryItemService;
import com.safralogic.backend.modules.inventory.application.service.FindInventoryItemService;
import com.safralogic.backend.modules.inventory.application.service.ListInventoryItemsService;
import com.safralogic.backend.modules.inventory.application.service.ListOperationInputsService;
import com.safralogic.backend.modules.inventory.application.service.ListStockMovementEntriesService;
import com.safralogic.backend.modules.inventory.application.service.RegisterStockEntryService;
import com.safralogic.backend.modules.inventory.application.service.ReplaceOperationInputsService;
import com.safralogic.backend.modules.inventory.application.service.UpdateInventoryItemService;
import com.safralogic.backend.modules.inventory.domain.dto.ItemSearch;
import com.safralogic.backend.modules.inventory.domain.dto.OperationInputLine;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class InventoryModuleFacadeImpl implements InventoryModuleFacade {

    private final CreateInventoryItemService createService;
    private final FindInventoryItemService findService;
    private final ListInventoryItemsService listService;
    private final UpdateInventoryItemService updateService;
    private final DeleteInventoryItemService deleteService;
    private final RegisterStockEntryService entryService;
    private final AdjustStockService adjustService;
    private final ListStockMovementEntriesService movementsService;
    private final ListOperationInputsService listInputsService;
    private final ReplaceOperationInputsService replaceInputsService;

    @Override
    public InventoryItem createItem(CreateInventoryItemService.Request request) {
        return createService.execute(request);
    }

    @Override
    public InventoryItem findItem(Long id, String userId) {
        return findService.execute(id, userId);
    }

    @Override
    public Page<InventoryItem> listItems(String userId, ItemSearch search, Pageable pageable) {
        return listService.execute(userId, search, pageable);
    }

    @Override
    public InventoryItem updateItem(UpdateInventoryItemService.Request request) {
        return updateService.execute(request);
    }

    @Override
    public void deleteItem(Long id, String userId) {
        deleteService.execute(id, userId);
    }

    @Override
    public StockMovement registerEntry(Long itemId, BigDecimal quantity, BigDecimal unitCost, LocalDate date,
            String note, String userId) {
        return entryService.execute(new RegisterStockEntryService.Request(itemId, quantity, unitCost, date, note,
                userId));
    }

    @Override
    public StockMovement adjustStock(Long itemId, BigDecimal countedBalance, String reason, String userId) {
        return adjustService.execute(new AdjustStockService.Request(itemId, countedBalance, reason, userId));
    }

    @Override
    public Page<StockMovementEntry> listMovements(Long itemId, String userId, Pageable pageable) {
        return movementsService.execute(itemId, userId, pageable);
    }

    @Override
    public List<OperationInputLine> listOperationInputs(Long operationId, String userId) {
        return listInputsService.execute(operationId, userId);
    }

    @Override
    public List<OperationInputLine> replaceOperationInputs(Long operationId,
            List<ReplaceOperationInputsService.Line> lines, String userId) {
        return replaceInputsService.execute(operationId, lines, userId);
    }
}
