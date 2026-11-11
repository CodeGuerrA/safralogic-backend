package com.safralogic.backend.modules.agrocalculator.domain.exception;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.shared.exception.DomainRuleException;

import lombok.Getter;

/**
 * O modelo ou a calculadora recusou um dado do cálculo: valor ausente, negativo, fora da faixa ou CTC zero.
 */
@Getter
public class AgroCalculationInputException extends DomainRuleException {

    private final AgroCalculationErrorCode errorCode;

    public AgroCalculationInputException(AgroCalculationErrorCode errorCode, String message) {
        super(errorCode.getMessageKey(), message);
        this.errorCode = errorCode;
    }
}
