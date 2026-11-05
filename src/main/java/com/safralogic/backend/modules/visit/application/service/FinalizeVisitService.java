package com.safralogic.backend.modules.visit.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.dto.FinalizeVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class FinalizeVisitService {

    private final VisitFindPort findPort;
    private final VisitSavePort savePort;

    public Visit execute(FinalizeVisitDomainRequest request) {
        log.info("Finalizando visita: id={}", request.visitId());

        Visit visit = findPort.findById(request.visitId())
                .orElseThrow(() -> new VisitNotFoundException(request.visitId()));

        if (visit.getStatus() == VisitStatus.FINALIZED) {
            // Finalizar é um estado final absoluto (PUT): o reenvio do app offline devolve a visita
            // como está, sem refazer horaFim e sem erro. Não precisa de chave nem de coluna nova.
            log.info("Visita já finalizada, reenvio ignorado: id={}", request.visitId());
            return visit;
        }

        visit.finish();

        Visit saved = savePort.save(visit);
        log.info("Visita finalizada: id={}, dataFim={}, horaFim={}", saved.getId(), saved.getDataFim(), saved.getHoraFim());
        return saved;
    }
}
