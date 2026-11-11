package com.safralogic.backend.modules.operation.domain.exception;

import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;

import lombok.Getter;

/**
 * Recusa da própria operação: a situação dela não admite a mudança pedida (editar ou reagendar a finalizada,
 * reabrir a que não está finalizada). O domínio não escolhe status HTTP; a aplicação traduz esta recusa para a
 * exceção que a API e o chat sabem responder.
 */
@Getter
public class OperationStateException extends RuntimeException {

    private final OperationErrorCode errorCode;
    private final Long operationId;

    public OperationStateException(OperationErrorCode errorCode, String message, Long operationId) {
        super(message);
        this.errorCode = errorCode;
        this.operationId = operationId;
    }
}
