package com.safralogic.backend.modules.producer.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

/**
 * Exceção lançada quando a validação de um produtor falha.
 */
public class ProducerValidationException extends BusinessException {

    public ProducerValidationException(ProducerErrorCode errorCode, String message) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST);
    }
}
