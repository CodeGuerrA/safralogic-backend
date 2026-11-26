package com.safralogic.backend.modules.operation.application.facade;

import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.entity.Operation;

/**
 * Entrada do módulo de operações. Quem está fora do módulo recebe só o papel que usa
 * ({@link OwnedOperationFinder}, {@link LockedOperationFinder}, {@link OperationAssistantAccess},
 * {@link OperationsByCycleLister}, {@link OperationPageLister} ou {@link PendingOperationSummaryLister});
 * a lista completa fica para o controlador.
 */
public interface OperationModuleFacade
        extends PendingOperationSummaryLister, OperationPageLister, OperationAssistantAccess, LockedOperationFinder {

    Operation updateOperation(UpdateOperationDomainRequest request);

    void deleteOperation(Long id, String userId);

    /** Restaura uma operação excluída; a posse é checada na própria consulta. */
    Operation restoreOperation(Long id, String userId);
}
