package com.safralogic.backend.modules.producer.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção base abstrata para todas as exceções do módulo Producer.
 * Subclasses definem seus próprios contextos específicos.
 */
@Getter
public abstract class ProducerException extends BusinessException {

    private final Long producerId;

    protected ProducerException(String errorCode, String message, HttpStatus httpStatus, Long producerId) {
        super(errorCode, message, httpStatus);
        this.producerId = producerId;
        if (producerId != null) {
            addMetadata("producerId", producerId);
        }
    }

    protected ProducerException(String errorCode, String message, HttpStatus httpStatus, Long producerId,
            Throwable cause) {
        super(errorCode, message, cause, httpStatus);
        this.producerId = producerId;
        if (producerId != null) {
            addMetadata("producerId", producerId);
        }
    }
}
