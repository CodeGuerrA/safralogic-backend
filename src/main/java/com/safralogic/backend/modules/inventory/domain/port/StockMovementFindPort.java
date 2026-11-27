package com.safralogic.backend.modules.inventory.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;

/** Lê um lançamento do extrato pelo id. */
public interface StockMovementFindPort {

    Optional<StockMovement> findById(Long id);
}
