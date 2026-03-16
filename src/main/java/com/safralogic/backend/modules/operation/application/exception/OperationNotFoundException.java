package com.safralogic.backend.modules.operation.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção lançada quando uma operação não é encontrada no sistema.
 * Segue o padrão de BusinessException com resolveStatus para consistência.
 */
@Getter
public class OperationNotFoundException extends BusinessException {

    private static final String METADATA_OPERATION_ID = "operationId";
    private final OperationErrorCode operationErrorCode;
    private final Long operationId;

    private static HttpStatus resolveStatus(OperationErrorCode errorCode) {
        return switch (errorCode) {
            case OPERATION_NOT_FOUND -> HttpStatus.NOT_FOUND;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    /**
     * Construtor para recurso não encontrado.
     *
     * @param errorCode   Código de erro específico do domínio
     * @param message     Mensagem detalhada para log e depuração
     * @param operationId Identificador da operação não encontrada
     */
    public OperationNotFoundException(OperationErrorCode errorCode, String message, Long operationId) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.operationErrorCode = errorCode;
        this.operationId = operationId;
        if (operationId != null) {
            addMetadata(METADATA_OPERATION_ID, operationId);
        }
    }
}
