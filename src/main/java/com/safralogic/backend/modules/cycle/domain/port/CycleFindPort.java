package com.safralogic.backend.modules.cycle.domain.port;

import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

public interface CycleFindPort {
    Optional<Cycle> findById(Long id);
    Optional<Cycle> findActiveByFieldId(Long fieldId);

    /** Reenvio do app: a safra que este usuário criou com este clientRequestId. */
    Optional<Cycle> findByCreatorAndClientRequestId(String createdBy, UUID clientRequestId);
}
