package com.safralogic.backend.modules.producer.application.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre erro de persistência no módulo Producer.
 */
public class ProducerPersistenceException extends BusinessException {

    public ProducerPersistenceException(String errorCode, String message, Long producerId, Throwable cause) {
        super(errorCode, message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        if (producerId != null) {
            addMetadata("producerId", producerId);
        }
    }
}
