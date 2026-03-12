package com.safralogic.backend.modules.operation.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Define o status da operação no sistema.
 */
@Getter
@RequiredArgsConstructor
public enum OperationStatus {
    PENDING("Pendente"),
    COMPLETED("Concluída");

    private final String description;
}