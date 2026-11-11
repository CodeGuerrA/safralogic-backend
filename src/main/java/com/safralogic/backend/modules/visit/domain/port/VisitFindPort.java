package com.safralogic.backend.modules.visit.domain.port;

import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.visit.domain.entity.Visit;

public interface VisitFindPort {
    Optional<Visit> findById(Long id);

    boolean existsOpenByCycleId(Long cycleId);

    /** Visita ativa que este usuário criou com este identificador de envio; nunca a de outro usuário. */
    Optional<Visit> findByUserIdAndClientRequestId(String userId, UUID clientRequestId);
}
