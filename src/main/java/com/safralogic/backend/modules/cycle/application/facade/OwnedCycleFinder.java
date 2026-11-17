package com.safralogic.backend.modules.cycle.application.facade;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

/** Papel de quem confere o dono de uma safra e a lê pelo id (404 se for de outra conta). Devolve a {@link Cycle}. */
public interface OwnedCycleFinder {

    Cycle findById(Long cycleId, String userId);
}
