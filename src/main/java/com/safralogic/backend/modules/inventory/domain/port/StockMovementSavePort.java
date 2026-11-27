package com.safralogic.backend.modules.inventory.domain.port;

import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;

/** Grava um lançamento novo no extrato; nunca altera nem apaga um existente. */
public interface StockMovementSavePort {

    StockMovement save(StockMovement movement);
}
