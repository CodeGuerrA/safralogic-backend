package com.safralogic.backend.modules.inventory.api.dto.response;

import java.time.LocalDate;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;

/** A operação de onde a saída veio, o bastante para dizer "Adubação de 16/11/2026, Talhão 01" e levar até ela. */
public record MovementOperationResponse(
        Long id,
        OperationType type,
        LocalDate date,
        Long fieldId,
        String fieldName) {
}
