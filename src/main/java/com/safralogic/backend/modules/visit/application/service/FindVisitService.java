package com.safralogic.backend.modules.visit.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class FindVisitService {

    private final VisitFindPort findPort;

    public Visit execute(Long id) {
        log.debug("Buscando visita: id={}", id);
        return findPort.findById(id)
                .orElseThrow(() -> new VisitNotFoundException(id));
    }
}
