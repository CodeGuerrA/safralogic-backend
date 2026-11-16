package com.safralogic.backend.modules.alert.domain.model;

import java.time.LocalDate;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;

/** A operação pendente como o módulo de alertas a enxerga: o suficiente para avisar e para levar até ela. */
public record OperationRef(
        Long operationId,
        String userId,
        Long fieldId,
        String fieldName,
        Long farmId,
        String farmName,
        OperationType type,
        LocalDate date) {
}
