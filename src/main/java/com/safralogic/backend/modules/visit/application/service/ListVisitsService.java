package com.safralogic.backend.modules.visit.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.domain.port.ActiveCycleFindPort;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitListPort;
import com.safralogic.backend.shared.pagination.SpringPages;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ListVisitsService {

    private final VisitListPort listPort;
    private final ActiveCycleFindPort cycleFindPort;

    public Page<Visit> execute(Long fieldId, Pageable pageable) {
        log.debug("Listando visitas do ciclo ativo: fieldId={}", fieldId);
        var cycleOptional = cycleFindPort.findActiveByFieldId(fieldId);
        if (cycleOptional.isEmpty()) {
            // Talhão sem safra ativa não tem visitas a mostrar: lista vazia, não erro.
            return Page.empty(pageable);
        }

        return SpringPages.toPage(
                listPort.findAllByCycleId(cycleOptional.get().getId(), SpringPages.toQuery(pageable)), pageable);
    }
}
