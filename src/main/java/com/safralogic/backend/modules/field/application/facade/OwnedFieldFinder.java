package com.safralogic.backend.modules.field.application.facade;

import com.safralogic.backend.modules.field.domain.entity.Field;

/**
 * Papel de quem confere o dono de um talhão e o lê pelo id (as guardas de acesso, os cálculos, o clima).
 * Devolve o {@link Field}; o {@link FieldReader} devolve só o resumo, para quem não precisa do talhão inteiro.
 */
public interface OwnedFieldFinder {

    Field findFieldById(Long id, String userId);
}
