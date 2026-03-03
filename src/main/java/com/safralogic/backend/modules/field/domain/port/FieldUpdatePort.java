package com.safralogic.backend.modules.field.domain.port;

import com.safralogic.backend.modules.field.domain.entity.Field;

/**
 * Port de Saída: Atualizar um Field (Talhão).
 */
public interface FieldUpdatePort {
    Field update(Field field);
}
