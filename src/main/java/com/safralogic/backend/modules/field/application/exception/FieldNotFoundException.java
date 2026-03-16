package com.safralogic.backend.modules.field.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção lançada quando um talhão não é encontrado no sistema.
 * Segue o padrão de BusinessException com resolveStatus para consistência.
 */
@Getter
public class FieldNotFoundException extends BusinessException {

    private static final String METADATA_FIELD_ID = "fieldId";
    private final FieldErrorCode fieldErrorCode;
    private final Long fieldId;

    private static HttpStatus resolveStatus(FieldErrorCode errorCode) {
        return switch (errorCode) {
            case FIELD_NOT_FOUND -> HttpStatus.NOT_FOUND;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    /**
     * Construtor para recurso não encontrado.
     *
     * @param errorCode Código de erro específico do domínio
     * @param message   Mensagem detalhada para log e depuração
     * @param fieldId   Identificador do talhão não encontrado
     */
    public FieldNotFoundException(FieldErrorCode errorCode, String message, Long fieldId) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.fieldErrorCode = errorCode;
        this.fieldId = fieldId;
        if (fieldId != null) {
            addMetadata(METADATA_FIELD_ID, fieldId);
        }
    }
}
