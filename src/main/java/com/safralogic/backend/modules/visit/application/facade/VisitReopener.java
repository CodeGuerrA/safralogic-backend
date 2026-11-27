package com.safralogic.backend.modules.visit.application.facade;

import com.safralogic.backend.modules.visit.domain.entity.Visit;

/** Papel de quem reabre uma visita finalizada (hoje, o Desfazer do assistente); confere o dono em cada chamada. */
public interface VisitReopener {

    /** Reabre a visita finalizada (OPEN, sem o fim); a de outra conta responde como inexistente. */
    Visit reopenVisit(Long visitId, String userId);
}
