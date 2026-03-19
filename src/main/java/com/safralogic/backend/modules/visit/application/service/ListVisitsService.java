package com.safralogic.backend.modules.visit.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ListVisitsService {

    private final VisitListPort listPort;

    public Page<Visit> execute(Long fieldId, Pageable pageable) {
        log.debug("Listando visitas: fieldId={}, page={}", fieldId, pageable.getPageNumber());
        return listPort.findAllByFieldId(fieldId, pageable);
    }
}
