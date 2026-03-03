package com.safralogic.backend.modules.field.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;

/**
 * Lançada quando o talhão não é encontrado pelo ID.
 */
public class FieldNotFoundException extends FieldException {

    public FieldNotFoundException(Long fieldId) {
        super(
                FieldErrorCode.FIELD_NOT_FOUND.getMessageKey(),
                "Field Not Found",
                HttpStatus.NOT_FOUND,
                fieldId);
    }
}
