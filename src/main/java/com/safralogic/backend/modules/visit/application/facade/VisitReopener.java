package com.safralogic.backend.modules.visit.application.facade;

import java.time.LocalDate;
import java.time.LocalTime;

import com.safralogic.backend.modules.visit.domain.entity.Visit;

/** Papel de quem reabre uma visita finalizada (hoje, o Desfazer do assistente); confere o dono em cada chamada. */
public interface VisitReopener {

    /**
     * Reabre a visita finalizada (OPEN, sem o fim), só se ela continua finalizada com este fim; senão, a mudança
     * foi de outra pessoa e a recusa é {@code VISIT_FINISH_CHANGED} (409). A de outra conta responde como inexistente.
     */
    Visit reopenVisit(Long visitId, String userId, LocalDate expectedEndDate, LocalTime expectedEndTime);
}
