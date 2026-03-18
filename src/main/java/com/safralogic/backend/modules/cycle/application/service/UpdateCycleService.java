package com.safralogic.backend.modules.cycle.application.service;

import java.time.LocalDate;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.dto.UpdateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateCycleService {

    private final CycleFindPort findPort;
    private final CycleSavePort savePort;

    public Cycle execute(UpdateCycleDomainRequest request) {
        log.info("Atualizando ciclo: id={}", request.cycleId());

        Cycle cycle = findPort.findById(request.cycleId())
                .orElseThrow(() -> new CycleNotFoundException(request.cycleId()));

        if (cycle.getStatus() == CycleStatus.COMPLETED) {
            throw new CycleBusinessException(CycleErrorCode.CYCLE_ALREADY_COMPLETED,
                    "Ciclo já encerrado: id=" + request.cycleId());
        }

        if (request.name() != null) {
            cycle.setName(request.name());
        }
        if (request.startDate() != null) {
            cycle.setStartDate(request.startDate());
        }
        if (request.status() == CycleStatus.COMPLETED) {
            cycle.setStatus(CycleStatus.COMPLETED);
            cycle.setEndDate(LocalDate.now());
        }

        Cycle updated = savePort.save(cycle);
        log.info("Ciclo atualizado: id={}, status={}", updated.getId(), updated.getStatus());
        return updated;
    }
}
