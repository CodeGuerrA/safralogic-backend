package com.safralogic.backend.modules.inventory.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.inventory.domain.dto.ItemSearch;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;

/** Papel de quem só lê o estoque do usuário (hoje, o assistente): saldo dos insumos e extrato de movimentos. */
public interface InventoryAssistantAccess {

    Page<InventoryItem> listItems(String userId, ItemSearch search, Pageable pageable);

    /** Extrato do insumo, do mais recente ao mais antigo; o insumo de outro usuário responde 404. */
    Page<StockMovementEntry> listMovements(Long itemId, String userId, Pageable pageable);
}
