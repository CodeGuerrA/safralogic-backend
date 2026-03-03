package com.safralogic.backend.modules.field.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção abstrata base para o módulo Field.
 * Todas as exceções específicas de Field devem estender esta classe.
 */
@Getter
public abstract class FieldException extends BusinessException {

    private final Long fieldId;

    protected FieldException(String messageKey, String internalMessage, HttpStatus status, Long fieldId) {
        super(messageKey, internalMessage, status);
        this.fieldId = fieldId;
        if (fieldId != null) {
            super.addMetadata("fieldId", fieldId.toString());
        }
    }
}
