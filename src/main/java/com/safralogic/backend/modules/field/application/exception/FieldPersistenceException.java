package com.safralogic.backend.modules.field.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;

/**
 * Lançada quando ocorre um erro de persistência num Field.
 */
public class FieldPersistenceException extends FieldException {

    public FieldPersistenceException(Long fieldId, Throwable cause) {
        super(
                FieldErrorCode.FIELD_PERSISTENCE_ERROR.getMessageKey(),
                "Error persisting Field: " + cause.getMessage(),
                HttpStatus.INTERNAL_SERVER_ERROR,
                fieldId);
    }
}
