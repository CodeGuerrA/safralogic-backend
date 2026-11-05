package com.safralogic.backend.modules.field.domain.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.field.domain.entity.Field;

/**
 * Port de Saída: Buscar um Field (Talhão) por ID.
 */
public interface FieldFindPort {
    Optional<Field> findById(Long id);

    Optional<Field> findByIdAndFarmId(Long id, Long farmId);

    /** Reenvio do app: o talhão que ESTE usuário criou com este clientRequestId (nunca só pelo UUID). */
    Optional<Field> findByCreatorAndClientRequestId(String createdBy, UUID clientRequestId);

    List<Field> findByFarmId(Long farmId);

    Optional<Field> findFieldByIdentification(String userId, String identification);
}
