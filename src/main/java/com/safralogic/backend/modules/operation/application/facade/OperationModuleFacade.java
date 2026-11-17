package com.safralogic.backend.modules.operation.application.facade;

import java.math.BigDecimal;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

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

    /** Operações do ciclo sem custo, da mais recente à mais antiga; o ciclo tem de ser do usuário. */
    Page<Operation> listWithoutCostByCycle(Long cycleId, Pageable pageable, String userId);

    Operation updateOperation(UpdateOperationDomainRequest request);

    /**
     * Corrige só o custo (null = sem custo), em operação pendente ou finalizada e sem reabri-la. Recusa com 422 se a
     * safra já foi encerrada.
     */
    Operation updateCost(Long id, BigDecimal cost, String userId);

    /**
     * Finaliza a operação guardando o relato do que foi feito. Relato {@code null} é o cliente antigo (o app do
     * celular, que ainda não manda o relato): finaliza sem relato. Relato só de espaços é recusado.
     */
    Operation finalizeOperation(Long id, String userId, String completionNotes);

    /** Volta uma operação finalizada para pendente, para ser corrigida. */
    Operation reopenOperation(Long id, String userId);

    void deleteOperation(Long id, String userId);

    /** Restaura uma operação excluída; a posse é checada na própria consulta. */
    Operation restoreOperation(Long id, String userId);
}
