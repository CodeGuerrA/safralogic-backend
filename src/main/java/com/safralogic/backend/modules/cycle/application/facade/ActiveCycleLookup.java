package com.safralogic.backend.modules.cycle.application.facade;

import java.util.Optional;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

/** Papel de quem só precisa da safra em andamento de um talhão do usuário (hoje, o assistente). */
public interface ActiveCycleLookup {

    /** A safra em andamento do talhão, se houver; confere o dono do talhão. */
    Optional<Cycle> findActiveCycle(Long fieldId, String userId);
}
