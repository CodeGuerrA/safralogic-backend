package com.safralogic.backend.modules.operation.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção lançada quando uma operação agrícola não é encontrada no sistema.
 * Segue o padrão de BusinessException com metadados para auditoria.
 */
@Getter
public class OperationNotFoundException extends BusinessException {

    private static final String METADATA_OPERATION_ID = "operationId";
    private final OperationErrorCode operationErrorCode;
    private final Long operationId;

    /**
     * Construtor completo com código de erro, mensagem, ID da operação e causa.
     */
    public OperationNotFoundException(OperationErrorCode errorCode, String message, Long operationId, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.operationErrorCode = errorCode;
        this.operationId = operationId;
        addMetadata(METADATA_OPERATION_ID, operationId);
    }

    /**
     * Construtor com mensagem padrão de operação não encontrada, ID da operação e
     * causa.
     */
    public OperationNotFoundException(String message, Long operationId, Throwable cause) {
        super(OperationErrorCode.OPERATION_NOT_FOUND.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.operationErrorCode = OperationErrorCode.OPERATION_NOT_FOUND;
        this.operationId = operationId;
        addMetadata(METADATA_OPERATION_ID, operationId);
    }

    /**
     * Construtor com código de erro, mensagem e ID da operação.
     */
    public OperationNotFoundException(OperationErrorCode errorCode, String message, Long operationId) {
        super(errorCode.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.operationErrorCode = errorCode;
        this.operationId = operationId;
        addMetadata(METADATA_OPERATION_ID, operationId);
    }

    /**
     * Construtor com mensagem padrão de operação não encontrada e ID da operação.
     */
    public OperationNotFoundException(String message, Long operationId) {
        super(OperationErrorCode.OPERATION_NOT_FOUND.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.operationErrorCode = OperationErrorCode.OPERATION_NOT_FOUND;
        this.operationId = operationId;
        addMetadata(METADATA_OPERATION_ID, operationId);
    }

    /**
     * Construtor simplificado que recebe apenas o ID da operação.
     * Útil para chamadas breves em serviços de busca.
     */
    public OperationNotFoundException(Long operationId) {
        this("Operacao nao encontrada", operationId);
    }
}
