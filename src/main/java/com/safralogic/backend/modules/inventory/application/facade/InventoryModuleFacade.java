package com.safralogic.backend.modules.inventory.application.facade;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.inventory.application.service.CreateInventoryItemService;
import com.safralogic.backend.modules.inventory.application.service.ReplaceOperationInputsService;
import com.safralogic.backend.modules.inventory.application.service.UpdateInventoryItemService;
import com.safralogic.backend.modules.inventory.domain.dto.ItemSearch;
import com.safralogic.backend.modules.inventory.domain.dto.OperationInputLine;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;

/** Entrada única do módulo de estoque para a camada de API. */
public interface InventoryModuleFacade {

    InventoryItem createItem(CreateInventoryItemService.Request request);

    InventoryItem findItem(Long id, String userId);

    Page<InventoryItem> listItems(String userId, ItemSearch search, Pageable pageable);

    InventoryItem updateItem(UpdateInventoryItemService.Request request);

    void deleteItem(Long id, String userId);

    StockMovement registerEntry(Long itemId, BigDecimal quantity, BigDecimal unitCost, LocalDate date, String note,
            String userId);

    StockMovement adjustStock(Long itemId, BigDecimal countedBalance, String reason, String userId);

    Page<StockMovementEntry> listMovements(Long itemId, String userId, Pageable pageable);

    List<OperationInputLine> listOperationInputs(Long operationId, String userId);

    List<OperationInputLine> replaceOperationInputs(Long operationId, List<ReplaceOperationInputsService.Line> lines,
            String userId);
}
