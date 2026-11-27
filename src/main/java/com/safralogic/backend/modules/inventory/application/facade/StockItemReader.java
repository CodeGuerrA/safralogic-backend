package com.safralogic.backend.modules.inventory.application.facade;

import com.safralogic.backend.modules.inventory.domain.dto.StockItemView;

/** Papel de quem lê um insumo do usuário pelo id (hoje, as propostas do assistente); confere o dono em cada chamada. */
public interface StockItemReader {

    /** O insumo pelo id; o de outra conta responde igual ao que não existe. */
    StockItemView findItem(Long itemId, String userId);
}
