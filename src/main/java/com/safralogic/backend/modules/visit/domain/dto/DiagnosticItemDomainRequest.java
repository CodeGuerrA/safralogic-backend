package com.safralogic.backend.modules.visit.domain.dto;

import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;

/**
 * @param libraryItemId item da biblioteca pelo id (opcional); quando presente vale mais que o nome.
 */
public record DiagnosticItemDomainRequest(String name, SeverityLevel nivel, Long libraryItemId) {

    public DiagnosticItemDomainRequest(String name, SeverityLevel nivel) {
        this(name, nivel, null);
    }
}
