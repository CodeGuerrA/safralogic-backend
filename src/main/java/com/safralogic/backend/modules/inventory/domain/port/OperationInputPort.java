package com.safralogic.backend.modules.inventory.domain.port;

import java.util.List;

import com.safralogic.backend.modules.inventory.domain.entity.OperationInput;

public interface OperationInputPort {

    List<OperationInput> findByOperationId(Long operationId);

    OperationInput save(OperationInput input);

    void deleteByOperationId(Long operationId);

    /** Há operação ainda sem baixa que planeja gastar este insumo: ele não pode sair do cadastro. */
    boolean existsUnconsumedByItemId(Long itemId);
}
