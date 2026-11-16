package com.safralogic.backend.modules.inventory.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

/** Extrato do insumo: só grava lançamento novo, nunca altera nem apaga um existente. */
public interface StockMovementPort {

    StockMovement save(StockMovement movement);

    Optional<StockMovement> findById(Long id);

    /** Do mais recente para o mais antigo. */
    PageResult<StockMovement> listByItemId(Long itemId, PageQuery pageQuery);
}
