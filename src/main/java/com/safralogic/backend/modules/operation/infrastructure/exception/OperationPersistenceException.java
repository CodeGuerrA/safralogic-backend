package com.safralogic.backend.modules.operation.infrastructure.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção lançada para erros técnicos ou de persistência no módulo de Operação
 * Agrícola.
 * Segue o padrão de BusinessException com metadados para auditoria.
 */
@Getter
public class OperationPersistenceException extends BusinessException {

    private static final String METADATA_OPERATION_ID = "operationId";
    private final OperationErrorCode operationErrorCode;
    private final Long operationId;

    /**
     * Construtor completo com código de erro, mensagem, ID da operação e causa.
     */
    public OperationPersistenceException(OperationErrorCode errorCode, String message, Long operationId,
            Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        this.operationErrorCode = errorCode;
        this.operationId = operationId;
        addMetadata(METADATA_OPERATION_ID, operationId);
    }

    /**
     * Construtor com código padrão de erro de atualização, mensagem, ID da operação
     * e causa.
     */
    public OperationPersistenceException(String message, Long operationId, Throwable cause) {
        super(OperationErrorCode.OPERATION_UPDATE_FAILED.getMessageKey(), message, cause,
                HttpStatus.INTERNAL_SERVER_ERROR);
        this.operationErrorCode = OperationErrorCode.OPERATION_UPDATE_FAILED;
        this.operationId = operationId;
        addMetadata(METADATA_OPERATION_ID, operationId);
    }

    /**
     * Construtor com código de erro, mensagem e ID da operação.
     */
    public OperationPersistenceException(OperationErrorCode errorCode, String message, Long operationId) {
        super(errorCode.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.operationErrorCode = errorCode;
        this.operationId = operationId;
        addMetadata(METADATA_OPERATION_ID, operationId);
    }

    /**
     * Construtor com código padrão de erro de atualização, mensagem e ID da
     * operação.
     */
    public OperationPersistenceException(String message, Long operationId) {
        super(OperationErrorCode.OPERATION_UPDATE_FAILED.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.operationErrorCode = OperationErrorCode.OPERATION_UPDATE_FAILED;
        this.operationId = operationId;
        addMetadata(METADATA_OPERATION_ID, operationId);
    }
}
