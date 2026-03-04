package com.safralogic.backend.modules.field.application.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import org.springframework.http.HttpStatus;

/**
 * Lançada quando ocorre um erro de persistência num Field.
 */
public class FieldPersistenceException extends BusinessException {

    public FieldPersistenceException(Long fieldId, Throwable cause) {
        super(FieldErrorCode.FIELD_PERSISTENCE_ERROR.getMessageKey(), "Error persisting Field: " + cause.getMessage(), cause, HttpStatus.INTERNAL_SERVER_ERROR);
        if (fieldId != null) {
            addMetadata("fieldId", fieldId);
        }
    }
}
