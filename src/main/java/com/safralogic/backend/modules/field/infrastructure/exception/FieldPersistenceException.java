package com.safralogic.backend.modules.field.infrastructure.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção lançada para erros técnicos ou de persistência no módulo de Talhão.
 * Segue o padrão de BusinessException com metadados para auditoria.
 */
@Getter
public class FieldPersistenceException extends BusinessException {

    private static final String METADATA_FIELD_ID = "fieldId";
    private final FieldErrorCode fieldErrorCode;
    private final Long fieldId;

    /**
     * Construtor completo com código de erro, mensagem, ID do talhão e causa.
     */
    public FieldPersistenceException(FieldErrorCode errorCode, String message, Long fieldId, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        this.fieldErrorCode = errorCode;
        this.fieldId = fieldId;
        addMetadata(METADATA_FIELD_ID, fieldId);
    }

    /**
     * Construtor com código padrão de erro de persistência, mensagem, ID do talhão
     * e causa.
     */
    public FieldPersistenceException(String message, Long fieldId, Throwable cause) {
        super(FieldErrorCode.FIELD_PERSISTENCE_ERROR.getMessageKey(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        this.fieldErrorCode = FieldErrorCode.FIELD_PERSISTENCE_ERROR;
        this.fieldId = fieldId;
        addMetadata(METADATA_FIELD_ID, fieldId);
    }

    /**
     * Construtor com código de erro, mensagem e ID do talhão.
     */
    public FieldPersistenceException(FieldErrorCode errorCode, String message, Long fieldId) {
        super(errorCode.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.fieldErrorCode = errorCode;
        this.fieldId = fieldId;
        addMetadata(METADATA_FIELD_ID, fieldId);
    }

    /**
     * Construtor com código padrão de erro de persistência, mensagem e ID do
     * talhão.
     */
    public FieldPersistenceException(String message, Long fieldId) {
        super(FieldErrorCode.FIELD_PERSISTENCE_ERROR.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.fieldErrorCode = FieldErrorCode.FIELD_PERSISTENCE_ERROR;
        this.fieldId = fieldId;
        addMetadata(METADATA_FIELD_ID, fieldId);
    }
}
