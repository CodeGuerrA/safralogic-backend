package com.safralogic.backend.modules.field.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção unificada para regras de negócio e falhas técnicas do módulo de
 * Talhão.
 * Segue o padrão estabelecido nos módulos de Produtor e Fazenda.
 */
@Getter
public class FieldBusinessException extends BusinessException {

    private static final String METADATA_FIELD_ID = "fieldId";
    private final FieldErrorCode fieldErrorCode;
    private final Long fieldId;

    private static HttpStatus resolveStatus(FieldErrorCode errorCode) {
        return switch (errorCode) {
            case FIELD_CREATION_FAILED, FIELD_UPDATE_FAILED, FIELD_DEACTIVATION_FAILED, FIELD_READ_FAILED ->
                HttpStatus.INTERNAL_SERVER_ERROR;
            default -> HttpStatus.BAD_REQUEST;
        };
    }

    /**
     * Construtor para violações de regras de negócio (Camada de Aplicação).
     *
     * @param errorCode Código de erro específico do domínio
     * @param message   Mensagem detalhada para log e depuração
     * @param fieldId   Identificador do recurso relacionado
     */
    public FieldBusinessException(FieldErrorCode errorCode, String message, Long fieldId) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.fieldErrorCode = errorCode;
        this.fieldId = fieldId;
        if (fieldId != null) {
            addMetadata(METADATA_FIELD_ID, fieldId);
        }
    }

    /**
     * Construtor para erros técnicos encapsulados (Camada de Infraestrutura).
     *
     * @param errorCode Código de erro específico do domínio
     * @param message   Mensagem descrevendo a falha técnica
     * @param fieldId   Identificador do recurso relacionado
     * @param cause     A causa raiz da exceção
     */
    public FieldBusinessException(FieldErrorCode errorCode, String message, Long fieldId, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.fieldErrorCode = errorCode;
        this.fieldId = fieldId;
        if (fieldId != null) {
            addMetadata(METADATA_FIELD_ID, fieldId);
        }
    }
}
