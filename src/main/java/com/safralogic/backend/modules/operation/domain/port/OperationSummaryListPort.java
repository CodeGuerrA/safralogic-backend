package com.safralogic.backend.modules.operation.domain.port;

import java.util.Collection;
import java.util.List;

import com.safralogic.backend.modules.operation.domain.dto.response.OperationSummary;

/** Resumos de operações pelos ids, para quem mostra de qual operação algo veio (o extrato do estoque). */
public interface OperationSummaryListPort {

    /**
     * Dentre os ids, as operações ativas deste usuário, de qualquer status. O dono entra na própria consulta:
     * a operação de outro usuário não volta, mesmo com o id certo.
     */
    List<OperationSummary> listSummariesByIdsAndUserId(Collection<Long> operationIds, String userId);
}
