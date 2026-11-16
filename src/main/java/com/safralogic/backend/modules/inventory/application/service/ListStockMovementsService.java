package com.safralogic.backend.modules.inventory.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.modules.inventory.domain.port.StockMovementPort;
import com.safralogic.backend.shared.pagination.SpringPages;

import lombok.RequiredArgsConstructor;

/** Extrato do insumo, do mais recente ao mais antigo; a posse do insumo é conferida antes. */
@Service
@RequiredArgsConstructor
public class ListStockMovementsService {

    private final FindInventoryItemService findService;
    private final StockMovementPort movementPort;

    public Page<StockMovement> execute(Long itemId, String userId, Pageable pageable) {
        findService.execute(itemId, userId);
        return SpringPages.toPage(movementPort.listByItemId(itemId, SpringPages.toQuery(pageable)), pageable);
    }
}
