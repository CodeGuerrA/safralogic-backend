package com.safralogic.backend.modules.visit.application.facade;

import com.safralogic.backend.modules.visit.domain.dto.FinalizeVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

/** Papel de quem finaliza uma visita e, no Desfazer, a reabre (hoje, o assistente); confere o dono em cada chamada. */
public interface VisitFinalizer extends OwnedVisitFinder {

    Visit finalizeVisit(FinalizeVisitDomainRequest request, String userId);

    /** Reabre a visita finalizada (OPEN, sem o fim); a de outra conta responde como inexistente. */
    Visit reopenVisit(Long visitId, String userId);
}
