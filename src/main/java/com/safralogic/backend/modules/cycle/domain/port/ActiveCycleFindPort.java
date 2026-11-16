package com.safralogic.backend.modules.cycle.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

/** Papel de quem só precisa da safra em andamento do talhão (as listas por talhão). */
public interface ActiveCycleFindPort {

    Optional<Cycle> findActiveByFieldId(Long fieldId);
}
