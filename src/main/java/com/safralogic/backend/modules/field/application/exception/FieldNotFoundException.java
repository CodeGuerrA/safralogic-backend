package com.safralogic.backend.modules.field.application.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import org.springframework.http.HttpStatus;

/**
 * Lançada quando o talhão não é encontrado pelo ID.
 */
public class FieldNotFoundException extends BusinessException {

    public FieldNotFoundException(Long fieldId) {
        super(FieldErrorCode.FIELD_NOT_FOUND.getMessageKey(), "Field Not Found", HttpStatus.NOT_FOUND);
        if (fieldId != null) {
            addMetadata("fieldId", fieldId);
        }
    }
}
