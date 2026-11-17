package com.safralogic.backend.modules.field.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.field.domain.entity.Field;

/**
 * Port de Saída: Buscar um Field (Talhão). As leituras por id, por envio idempotente e por fazenda vêm dos
 * papéis {@link FieldByIdReader}, {@link FieldByCreatorRequestReader} e {@link FieldsByFarmReader}.
 */
public interface FieldFindPort extends FieldByIdReader, FieldByCreatorRequestReader, FieldsByFarmReader {

    Optional<Field> findFieldByIdentification(String userId, String identification);
}
