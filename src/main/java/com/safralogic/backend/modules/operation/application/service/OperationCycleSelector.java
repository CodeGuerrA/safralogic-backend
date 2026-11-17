package com.safralogic.backend.modules.operation.application.service;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.ActiveCycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleByIdFindPort;
import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;

import lombok.RequiredArgsConstructor;

/** A escolha da safra de uma operação nova: a pedida ou a ativa do talhão, que precisa ser do talhão e estar em andamento. */
@Component
@RequiredArgsConstructor
public class OperationCycleSelector {

    private final ActiveCycleFindPort activeCycleFindPort;
    private final CycleByIdFindPort cycleByIdFindPort;

    /**
     * cycleId é opcional no contrato: sem ele vale o ciclo ativo do talhão, como na visita. O 422
     * só sai depois de conferir, para a mensagem "sem safra ativa" nunca ser falsa.
     */
    public Long resolveCycleId(Long fieldId, Long requestedCycleId) {
        if (requestedCycleId != null) {
            return requestedCycleId;
        }
        return activeCycleFindPort.findActiveByFieldId(fieldId)
                .map(Cycle::getId)
                .orElseThrow(() -> new OperationBusinessException(
                        OperationErrorCode.OPERATION_NO_ACTIVE_CYCLE,
                        "Operação sem ciclo: o talhão não tem safra ativa. fieldId=" + fieldId, null));
    }

    /** A safra precisa ser do talhão da operação, como na visita, e estar em andamento: o encerramento exige zero operação pendente. */
    public Cycle requireOpenCycle(Long cycleId, Long fieldId) {
        Cycle cycle = cycleByIdFindPort.findById(cycleId)
                .filter(found -> found.isFromField(fieldId))
                .orElseThrow(() -> new CycleNotFoundException(
                        CycleErrorCode.CYCLE_NOT_FOUND_BY_FIELD_ID,
                        "Ciclo não encontrado neste talhão", cycleId));
        if (cycle.getStatus() == CycleStatus.COMPLETED) {
            throw new OperationBusinessException(OperationErrorCode.OPERATION_CYCLE_COMPLETED,
                    "Safra encerrada: não aceita operação nova. cycleId=" + cycleId, null);
        }
        return cycle;
    }
}
