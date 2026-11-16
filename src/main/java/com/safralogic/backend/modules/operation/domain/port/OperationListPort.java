package com.safralogic.backend.modules.operation.domain.port;

import java.util.List;

import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

public interface OperationListPort {
    PageResult<Operation> listByUserId(String userId, PageQuery pageQuery);

    PageResult<Operation> listByCycleId(Long cycleId, PageQuery pageQuery);

    /**
     * Operações ativas da safra ainda sem custo, da mais recente à mais antiga. A ordem é fixa (data, hora e id,
     * em ordem decrescente): o {@code sort} do pedido é ignorado para a página ser estável.
     */
    PageResult<Operation> listWithoutCostByCycleId(Long cycleId, PageQuery pageQuery);

    List<OperationResponseDetails> listDetailsByFieldNameAndUserId(String fieldName, String userId);

    List<OperationResponseDetails> listScheduledDetailsByUserId(String userId);
}
