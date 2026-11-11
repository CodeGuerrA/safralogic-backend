package com.safralogic.backend.modules.visit.application.service;

import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitListPort;
import com.safralogic.backend.shared.pagination.SpringPages;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Lista geral de visitas do usuário, com filtros opcionais por talhão e período. */
@Slf4j
@Service
@RequiredArgsConstructor
public class ListOwnerVisitsService {

    private final VisitListPort listPort;

    public Page<Visit> execute(String userId, Long fieldId, LocalDate from, LocalDate to, Pageable pageable) {
        log.debug("Listando visitas do usuário: fieldId={}, from={}, to={}", fieldId, from, to);
        return SpringPages.toPage(
                listPort.findAllByOwner(userId, fieldId, from, to, SpringPages.toQuery(pageable)), pageable);
    }
}
