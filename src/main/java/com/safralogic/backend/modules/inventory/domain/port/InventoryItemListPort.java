package com.safralogic.backend.modules.inventory.domain.port;

import com.safralogic.backend.modules.inventory.domain.dto.ItemSearch;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

public interface InventoryItemListPort {

    PageResult<InventoryItem> search(String userId, ItemSearch search, PageQuery pageQuery);
}
