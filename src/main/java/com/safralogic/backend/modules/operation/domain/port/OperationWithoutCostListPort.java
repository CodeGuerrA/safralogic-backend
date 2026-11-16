package com.safralogic.backend.modules.operation.domain.port;

import java.util.Collection;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

/** A lista "sem custo" da safra, que desconta o que o estoque já cobre. */
public interface OperationWithoutCostListPort {

    /**
     * Operações ativas da safra ainda sem custo, da mais recente à mais antiga. A ordem é fixa (data, hora e id,
     * em ordem decrescente): o {@code sort} do pedido é ignorado para a página ser estável.
     *
     * @param coveredOperationIds as que já têm custo pela baixa do estoque: ficam fora mesmo com o custo nulo
     */
    PageResult<Operation> listWithoutCostByCycleId(Long cycleId, Collection<Long> coveredOperationIds,
            PageQuery pageQuery);
}
