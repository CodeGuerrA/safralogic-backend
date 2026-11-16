package com.safralogic.backend.modules.operation.domain.port;

import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

/** Lista paginada das operações de uma safra. */
public interface OperationByCycleListPort {

    PageResult<Operation> listByCycleId(Long cycleId, PageQuery pageQuery);
}
