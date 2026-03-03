package com.safralogic.backend.modules.field.domain.port;

import com.safralogic.backend.modules.field.domain.entity.Field;

/**
 * Port de Saída: Salvar um Field (Talhão) no banco.
 */
public interface FieldSavePort {
    Field save(Field field);
}
