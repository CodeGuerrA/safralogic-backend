package com.safralogic.backend.modules.inventory.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.inventory.domain.dto.ItemSearch;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemListPort;
import com.safralogic.backend.shared.pagination.SpringPages;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ListInventoryItemsService {

    private final InventoryAccessGuard accessGuard;
    private final InventoryItemListPort listPort;

    public Page<InventoryItem> execute(String userId, ItemSearch search, Pageable pageable) {
        if (search.farmId() != null) {
            accessGuard.requireOwnedFarm(search.farmId(), userId);
        }
        return SpringPages.toPage(listPort.search(userId, search, SpringPages.toQuery(pageable)), pageable);
    }
}
