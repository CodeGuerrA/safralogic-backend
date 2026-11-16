package com.safralogic.backend.modules.operation.domain.dto.response;

import java.time.LocalDate;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;

/**
 * O que outro módulo precisa saber para dizer de qual operação algo veio ("Adubação de 16/11/2026, Talhão 01"):
 * tipo, data e talhão. Sem status, custo nem dono: quem pede só reconhece a operação, não a opera.
 */
public record OperationSummary(
        Long id,
        OperationType type,
        LocalDate date,
        Long fieldId,
        String fieldName) {
}
