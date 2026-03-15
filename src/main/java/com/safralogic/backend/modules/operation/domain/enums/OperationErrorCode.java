package com.safralogic.backend.modules.operation.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Códigos de erro específicos do módulo de operações.
 */
@Getter
@RequiredArgsConstructor
public enum OperationErrorCode {

    OPERATION_NOT_FOUND("error.operation.not.found", "The requested operation could not be found."),
    OPERATION_CREATION_FAILED("error.operation.creation.failed", "Failed to create operation."),
    OPERATION_UPDATE_FAILED("error.operation.update.failed", "Failed to update operation."),
    INVALID_OPERATION_DATA("error.operation.invalid.data", "The provided operation data is invalid."),
    OPERATION_DELETION_FAILED("error.operation.deletion.failed", "Failed to delete operation.");

    private final String messageKey;
    private final String defaultMessage;
}
