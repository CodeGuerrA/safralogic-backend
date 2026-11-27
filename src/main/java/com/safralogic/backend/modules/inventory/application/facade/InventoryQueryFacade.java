package com.safralogic.backend.modules.inventory.application.facade;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.inventory.application.service.FindInventoryItemService;
import com.safralogic.backend.modules.inventory.application.service.ListInventoryItemsService;
import com.safralogic.backend.modules.inventory.domain.dto.ItemSearch;
import com.safralogic.backend.modules.inventory.domain.dto.StockItemView;

import lombok.RequiredArgsConstructor;

/** Consultas de estoque para quem lê de fora do módulo (o assistente). Só lê: a gravação fica na {@link InventoryModuleFacade}. */
@Component
@RequiredArgsConstructor
public class InventoryQueryFacade implements StockItemNameSearch, StockItemReader {

    private static final int PAGE_SIZE = 20;

    private final ListInventoryItemsService listService;
    private final FindInventoryItemService findService;

    @Override
    public List<StockItemView> findByName(String userId, String name) {
        return listService.execute(userId, new ItemSearch(null, name, false),
                PageRequest.of(0, PAGE_SIZE, Sort.by("name"))).getContent().stream().map(StockItemView::of).toList();
    }

    @Override
    public StockItemView findItem(Long itemId, String userId) {
        return StockItemView.of(findService.execute(itemId, userId));
    }
}
