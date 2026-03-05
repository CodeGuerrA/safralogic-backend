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
     * Construtor para violações de regras de negócio (Camada de Aplicação).
     * Utilizado quando uma validação falha sem disparar uma exceção de sistema.
     *
     * @param errorCode Código de erro específico do domínio
     * @param message Mensagem detalhada para log e depuração
     * @param identifier Identificador do recurso relacionado (ID, Email, etc.)
     */
    public FieldPersistenceException(FieldErrorCode errorCode, String message, Long fieldId) {
        super(errorCode.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.fieldErrorCode = errorCode;
        this.fieldId = fieldId;
        addMetadata(METADATA_FIELD_ID, fieldId);
    }

    /**
     * Construtor para erros técnicos encapsulados (Camada de Infraestrutura).
     * Utilizado para envolver exceções de frameworks (Spring, Keycloak, etc.) mantendo o contexto.
     *
     * @param message Mensagem descrevendo a falha técnica
     * @param identifier Identificador do recurso relacionado
     * @param cause A causa raiz da exceção
     */
    public FieldPersistenceException(String message, Long fieldId, Throwable cause) {
        super(FieldErrorCode.FIELD_PERSISTENCE_ERROR.getMessageKey(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        this.fieldErrorCode = FieldErrorCode.FIELD_PERSISTENCE_ERROR;
        this.fieldId = fieldId;
        addMetadata(METADATA_FIELD_ID, fieldId);
    }
}
