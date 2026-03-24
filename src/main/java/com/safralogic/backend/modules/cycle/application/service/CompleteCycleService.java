package com.safralogic.backend.modules.cycle.application.service;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDate;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.dto.CompleteCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;
import com.safralogic.backend.modules.operation.domain.port.OperationFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompleteCycleService {

    private final CycleFindPort findPort;
    private final CycleSavePort savePort;
    private final VisitFindPort visitFindPort;
    private final OperationFindPort operationFindPort;

    public Cycle execute(CompleteCycleDomainRequest request) {
        log.info("Finalizando ciclo: id={}", request.cycleId());

        Cycle cycle = findPort.findById(request.cycleId())
                .orElseThrow(() -> new CycleNotFoundException(CycleErrorCode.CYCLE_NOT_FOUND,
                        "Ciclo não encontrado: id=" + request.cycleId(), request.cycleId()));

        if (cycle.getStatus() == CycleStatus.COMPLETED) {
            throw new CycleBusinessException(CycleErrorCode.CYCLE_ALREADY_COMPLETED,
                    "Ciclo já encerrado: id=" + request.cycleId());
        }

        if (visitFindPort.existsOpenByCycleId(request.cycleId())) {
            throw new CycleBusinessException(CycleErrorCode.CYCLE_HAS_OPEN_VISITS,
                    "Ciclo possui visitas técnicas em aberto: id=" + request.cycleId());
        }

        if (operationFindPort.existsPendingByCycleId(request.cycleId())) {
            throw new CycleBusinessException(CycleErrorCode.CYCLE_HAS_PENDING_OPERATIONS,
                    "Ciclo possui operações pendentes: id=" + request.cycleId());
        }

        cycle.setStatus(CycleStatus.COMPLETED);
        cycle.setEndDate(nowDate());

        Cycle completed = savePort.save(cycle);
        log.info("Ciclo finalizado: id={}, endDate={}", completed.getId(), completed.getEndDate());
        return completed;
    }
}
