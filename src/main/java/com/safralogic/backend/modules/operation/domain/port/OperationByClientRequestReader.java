package com.safralogic.backend.modules.operation.domain.port;

import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

/** Papel de quem confere se um envio já virou operação (a criação idempotente). */
public interface OperationByClientRequestReader {

    /** Operação ativa que este usuário criou com este identificador de envio; nunca a de outro usuário. */
    Optional<Operation> findByCreatorAndClientRequestId(String createdBy, UUID clientRequestId);
}
