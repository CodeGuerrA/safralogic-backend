package com.safralogic.backend.modules.inventory.application.facade;

import java.util.List;

import com.safralogic.backend.modules.inventory.domain.dto.StockItemView;

/** Papel de quem acha os insumos do usuário pelo nome e lê um deles (hoje, o assistente); confere o dono em cada chamada. */
public interface StockItemFinder {

    /** Até 20 insumos do usuário (de fazendas ativas) cujo nome contém o texto, por nome. */
    List<StockItemView> findByName(String userId, String name);

    /** O insumo pelo id; o de outra conta responde igual ao que não existe. */
    StockItemView findItem(Long itemId, String userId);
}
