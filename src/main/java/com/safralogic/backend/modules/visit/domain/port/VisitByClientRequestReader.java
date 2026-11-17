package com.safralogic.backend.modules.visit.domain.port;

import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.visit.domain.entity.Visit;

/** Papel de quem confere se um envio já virou visita (a criação idempotente). */
public interface VisitByClientRequestReader {

    /** Visita ativa que este usuário criou com este identificador de envio; nunca a de outro usuário. */
    Optional<Visit> findByUserIdAndClientRequestId(String userId, UUID clientRequestId);
}
