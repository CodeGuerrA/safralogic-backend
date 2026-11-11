package com.safralogic.backend.modules.operation.domain.exception;

import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.shared.exception.DomainRuleException;

import lombok.Getter;

/**
 * Recusa da própria operação: a situação dela não admite a mudança pedida (editar ou reagendar a finalizada,
 * reabrir a que não está finalizada). O domínio não escolhe status HTTP: a API responde 400 e o chat repassa a
 * mensagem, como a toda recusa do domínio.
 */
@Getter
public class OperationStateException extends DomainRuleException {

    private final OperationErrorCode errorCode;
    private final Long operationId;

    public OperationStateException(OperationErrorCode errorCode, String message, Long operationId) {
        super(errorCode.getMessageKey(), message);
        this.errorCode = errorCode;
        this.operationId = operationId;
    }
}
