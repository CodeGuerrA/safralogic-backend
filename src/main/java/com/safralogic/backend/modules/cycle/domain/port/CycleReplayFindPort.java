package com.safralogic.backend.modules.cycle.domain.port;

import java.util.Optional;
import java.util.UUID;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

/** Reenvio do app: a safra que este usuário criou com este clientRequestId. */
public interface CycleReplayFindPort {

    Optional<Cycle> findByCreatorAndClientRequestId(String createdBy, UUID clientRequestId);
}
