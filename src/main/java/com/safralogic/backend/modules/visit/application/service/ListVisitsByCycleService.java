package com.safralogic.backend.modules.visit.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitListPort;
import com.safralogic.backend.shared.pagination.SpringPages;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ListVisitsByCycleService {

    private final VisitListPort listPort;

    public Page<Visit> execute(Long cycleId, Pageable pageable) {
        log.debug("Listando visitas por ciclo: cycleId={}", cycleId);
        return SpringPages.toPage(
                listPort.findAllByCycleId(cycleId, SpringPages.toQuery(pageable)), pageable);
    }
}
