package com.safralogic.backend.modules.cycle.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.port.CycleByIdFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class FindCycleByIdService {

    private final CycleByIdFindPort findPort;

    public Cycle execute(Long cycleId) {
        log.debug("Buscando ciclo por id: cycleId={}", cycleId);
        return findPort.findById(cycleId)
                .orElseThrow(() -> new CycleNotFoundException(CycleErrorCode.CYCLE_NOT_FOUND,
                        "Ciclo não encontrado: id=" + cycleId, cycleId));
    }
}
