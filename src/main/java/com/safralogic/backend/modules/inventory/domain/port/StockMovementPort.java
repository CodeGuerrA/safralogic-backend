package com.safralogic.backend.modules.inventory.domain.port;

import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

/**
 * Extrato do insumo: só grava lançamento novo, nunca altera nem apaga um existente. Quem usa só parte dele depende
 * da porta menor ({@link StockMovementSavePort} ou {@link StockMovementFindPort}); esta fica para quem usa o conjunto.
 */
public interface StockMovementPort extends StockMovementSavePort, StockMovementFindPort {

    /** Do mais recente para o mais antigo. */
    PageResult<StockMovement> listByItemId(Long itemId, PageQuery pageQuery);
}
