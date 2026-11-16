package com.safralogic.backend.modules.operation.application.service;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.CycleByIdFindPort;
import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.port.OperationUpdatePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Corrige só o custo de uma operação, pendente ou finalizada, sem reabri-la (reabrir estorna o estoque do insumo).
 * Enquanto a safra está em andamento o custo é corrigível; depois do encerramento a conta econômica já fechou.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateOperationCostService {

    private final FindOperationService findOperationService;
    private final CycleByIdFindPort cycleFindPort;
    private final OperationUpdatePort updatePort;

    @Transactional
    public Operation execute(Long id, BigDecimal cost, String userId) {
        log.info("context=execute, action=updateOperationCost, id={}, userId={}", id, userId);

        // O dono entra na consulta, antes de olhar a safra: operação alheia responde 404 sem revelar o estado da safra.
        Operation operation = findOperationService.executeForUpdate(id, userId);

        requireCycleInProgress(operation);

        operation.changeCost(cost);
        Operation saved = updatePort.update(operation);
        log.info("context=execute, action=updateOperationCost, id={}, status=updated", saved.getId());
        return saved;
    }

    /** Operação sem safra (dado antigo) não tem conta a proteger; safra inexistente também não bloqueia. */
    private void requireCycleInProgress(Operation operation) {
        if (operation.getCycleId() == null) {
            return;
        }
        boolean cycleCompleted = cycleFindPort.findById(operation.getCycleId())
                .map(Cycle::getStatus)
                .filter(CycleStatus.COMPLETED::equals)
                .isPresent();
        if (cycleCompleted) {
            // Sem o id da safra na mensagem: ela vai para o log e o cliente só vê o texto do i18n.
            throw new OperationBusinessException(OperationErrorCode.OPERATION_COST_CYCLE_COMPLETED,
                    "Safra encerrada: o custo não muda depois do encerramento.", operation.getId());
        }
    }
}
