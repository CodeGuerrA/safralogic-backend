package com.safralogic.backend.modules.inventory.domain.port;

import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;

public interface InventoryItemSavePort {

    InventoryItem save(InventoryItem item);
}
