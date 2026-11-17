package com.safralogic.backend.modules.visit.application.facade;

import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

/** Papel de quem corrige uma visita e lê o estado atual antes (hoje, as ferramentas do assistente). */
public interface VisitEditor extends OwnedVisitFinder {

    Visit updateVisit(UpdateVisitDomainRequest request, String userId);
}
