package com.safralogic.backend.modules.inventory.application.facade;

import java.util.List;

import com.safralogic.backend.modules.inventory.domain.dto.StockItemView;

/** Papel de quem acha os insumos do usuário pelo nome que ele digitou (hoje, o resolvedor do assistente); só alcança os do dono. */
public interface StockItemNameSearch {

    /** Até 20 insumos do usuário (de fazendas ativas) cujo nome contém o texto, por nome. */
    List<StockItemView> findByName(String userId, String name);
}
