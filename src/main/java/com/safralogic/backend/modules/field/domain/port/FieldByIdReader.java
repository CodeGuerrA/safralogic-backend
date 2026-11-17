package com.safralogic.backend.modules.field.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.field.domain.entity.Field;

/** Papel de quem só precisa ler um talhão pelo id (a operação confere o talhão e a área antes de gravar). */
public interface FieldByIdReader {

    Optional<Field> findById(Long id);
}
