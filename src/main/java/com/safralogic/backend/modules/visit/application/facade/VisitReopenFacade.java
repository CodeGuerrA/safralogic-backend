package com.safralogic.backend.modules.visit.application.facade;

import java.time.LocalDate;
import java.time.LocalTime;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.visit.application.service.ReopenVisitService;
import com.safralogic.backend.modules.visit.application.service.VisitAccessGuard;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Entrada do Desfazer da finalização, numa fachada própria para a {@link VisitModuleFacadeImpl}, que já passa de
 * 5 colaboradores, não crescer. Mesma regra de acesso das demais escritas da visita: o dono do talhão primeiro (404
 * para outra conta), depois a safra em andamento (422 se encerrada).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VisitReopenFacade implements VisitReopener {

    private final VisitAccessGuard guard;
    private final ReopenVisitService reopenVisitService;

    @Override
    public Visit reopenVisit(Long visitId, String userId, LocalDate expectedEndDate, LocalTime expectedEndTime) {
        Visit visit = guard.requireOwned(visitId, userId);
        guard.requireWritableCycle(visit.getCycleId(), userId);
        log.info("Facade: reabrindo visita. id={}", visitId);
        return reopenVisitService.execute(visitId, expectedEndDate, expectedEndTime);
    }
}
