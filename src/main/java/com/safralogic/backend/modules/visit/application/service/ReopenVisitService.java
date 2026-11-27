package com.safralogic.backend.modules.visit.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitLockPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Reabre uma visita finalizada, com a visita travada até o fim da transação. O dono é conferido na fachada, antes daqui. */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class ReopenVisitService {

    private final VisitLockPort lockPort;
    private final VisitSavePort savePort;

    public Visit execute(Long visitId) {
        Visit visit = lockPort.findByIdForUpdate(visitId).orElseThrow(() -> new VisitNotFoundException(visitId));
        visit.reopen();
        Visit saved = savePort.save(visit);
        log.info("Visita reaberta: id={}", saved.getId());
        return saved;
    }
}
