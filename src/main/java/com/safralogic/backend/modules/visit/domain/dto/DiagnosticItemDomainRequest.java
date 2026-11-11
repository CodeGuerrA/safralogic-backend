package com.safralogic.backend.modules.visit.domain.dto;

import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;

/**
 * @param libraryItemId item da biblioteca pelo id (opcional); quando presente vale mais que o nome.
 */
public record DiagnosticItemDomainRequest(String name, SeverityLevel severity, Long libraryItemId) {
}
