package com.safralogic.backend.modules.field.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção lançada quando um talhão não é encontrado no sistema.
 * Segue o padrão de BusinessException com metadados para auditoria.
 */
@Getter
public class FieldNotFoundException extends BusinessException {

    private static final String METADATA_FIELD_ID = "fieldId";
    private final FieldErrorCode fieldErrorCode;
    private final Long fieldId;

    /**
     * Construtor completo com código de erro, mensagem, ID do talhão e causa.
     */
    public FieldNotFoundException(FieldErrorCode errorCode, String message, Long fieldId, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.fieldErrorCode = errorCode;
        this.fieldId = fieldId;
        addMetadata(METADATA_FIELD_ID, fieldId);
    }

    /**
     * Construtor com mensagem padrão de talhão não encontrado, ID do talhão e
     * causa.
     */
    public FieldNotFoundException(String message, Long fieldId, Throwable cause) {
        super(FieldErrorCode.FIELD_NOT_FOUND.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.fieldErrorCode = FieldErrorCode.FIELD_NOT_FOUND;
        this.fieldId = fieldId;
        addMetadata(METADATA_FIELD_ID, fieldId);
    }

    /**
     * Construtor com código de erro, mensagem e ID do talhão.
     */
    public FieldNotFoundException(FieldErrorCode errorCode, String message, Long fieldId) {
        super(errorCode.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.fieldErrorCode = errorCode;
        this.fieldId = fieldId;
        addMetadata(METADATA_FIELD_ID, fieldId);
    }

    /**
     * Construtor com mensagem padrão de talhão não encontrado e ID do talhão.
     */
    public FieldNotFoundException(String message, Long fieldId) {
        super(FieldErrorCode.FIELD_NOT_FOUND.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.fieldErrorCode = FieldErrorCode.FIELD_NOT_FOUND;
        this.fieldId = fieldId;
        addMetadata(METADATA_FIELD_ID, fieldId);
    }

    /**
     * Construtor simplificado que recebe apenas o ID do talhão.
     * Útil para chamadas breves em serviços de busca.
     */
    public FieldNotFoundException(Long fieldId) {
        this("Talhao nao encontrado", fieldId);
    }
}
