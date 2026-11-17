package com.safralogic.backend.modules.field.domain.port;

import java.util.List;

import com.safralogic.backend.modules.field.domain.entity.Field;

/** Papel de quem lê os talhões de uma fazenda (a cascata de desativação). */
public interface FieldsByFarmReader {

    List<Field> findByFarmId(Long farmId);
}
