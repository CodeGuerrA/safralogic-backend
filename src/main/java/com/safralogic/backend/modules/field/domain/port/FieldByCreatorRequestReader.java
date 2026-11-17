package com.safralogic.backend.modules.field.domain.port;

import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.field.domain.entity.Field;

/** Papel de quem confere se um envio do app já virou talhão (a criação idempotente). */
public interface FieldByCreatorRequestReader {

    /** Reenvio do app: o talhão que ESTE usuário criou com este clientRequestId (nunca só pelo UUID). */
    Optional<Field> findByCreatorAndClientRequestId(String createdBy, UUID clientRequestId);
}
