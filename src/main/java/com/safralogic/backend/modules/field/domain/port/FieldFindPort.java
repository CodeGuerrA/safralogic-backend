package com.safralogic.backend.modules.field.domain.port;

import java.util.List;
import java.util.Optional;

import com.safralogic.backend.modules.field.domain.entity.Field;

/**
 * Port de Saída: Buscar um Field (Talhão) por ID.
 */
public interface FieldFindPort {
    Optional<Field> findById(Long id);

    Optional<Field> findByIdAndFarmId(Long id, Long farmId);

    List<Field> findByFarmId(Long farmId);

    Optional<Field> findFieldByIdentification(String userId, String identification);

    List<Field> findByFarmName(String farmName, String userId);
}
