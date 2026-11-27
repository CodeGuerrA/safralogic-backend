package com.safralogic.backend.modules.visit.application.service;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteVisitService {

    private final VisitFindPort findPort;
    private final VisitSavePort savePort;

    public void execute(Long id) {
        log.info("Removendo visita (soft delete): id={}", id);

        Visit visit = findPort.findById(id)
                .orElseThrow(() -> new VisitNotFoundException(id));

        visit.deactivate(nowDateTime());
        savePort.save(visit);

        log.info("Visita desativada: id={}", id);
    }
}
