package com.safralogic.backend.modules.visit.application.facade;

import com.safralogic.backend.modules.visit.domain.entity.Visit;

/** Papel de quem confere o dono de uma visita e a lê pelo id (404 se for de outra conta). */
public interface OwnedVisitFinder {

    Visit findById(Long id, String userId);
}
