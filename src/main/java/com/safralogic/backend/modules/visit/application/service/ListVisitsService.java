package com.safralogic.backend.modules.visit.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ListVisitsService {

    private final VisitListPort listPort;
    private final CycleFindPort cycleFindPort;

    public Page<Visit> execute(Long fieldId, Pageable pageable) {
        log.debug("Listando visitas do ciclo ativo: fieldId={}", fieldId);
        var cycleOptional = cycleFindPort.findActiveByFieldId(fieldId);
        if (cycleOptional.isEmpty()) {
            throw new CycleNotFoundException(
                    CycleErrorCode.CYCLE_NOT_FOUND_BY_FIELD_ID,
                    "Nenhum ciclo ativo para fieldId=" + fieldId,
                    null);
        }

        return listPort.findAllByCycleId(cycleOptional.get().getId(), pageable);
    }
}
