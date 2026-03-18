package com.safralogic.backend.modules.cycle.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

public interface CycleFindPort {
    Optional<Cycle> findById(Long id);
    Optional<Cycle> findActiveByFieldId(Long fieldId);
}
