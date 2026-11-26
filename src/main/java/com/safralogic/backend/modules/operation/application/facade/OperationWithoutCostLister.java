package com.safralogic.backend.modules.operation.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

/** Papel de quem lista as operações de uma safra que ainda não têm custo. */
public interface OperationWithoutCostLister {

    /** Operações do ciclo sem custo, da mais recente à mais antiga; o ciclo tem de ser do usuário. */
    Page<Operation> listWithoutCostByCycle(Long cycleId, Pageable pageable, String userId);
}
