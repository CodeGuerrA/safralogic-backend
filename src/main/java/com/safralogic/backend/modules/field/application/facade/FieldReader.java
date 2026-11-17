package com.safralogic.backend.modules.field.application.facade;

import com.safralogic.backend.modules.field.domain.dto.FieldSummary;

/** Papel de quem lê um talhão pelo id; confere o dono (404 para o de outra conta). */
public interface FieldReader {

    FieldSummary findFieldById(Long id, String userId);
}
