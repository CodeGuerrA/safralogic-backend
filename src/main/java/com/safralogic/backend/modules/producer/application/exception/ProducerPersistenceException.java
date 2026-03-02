package com.safralogic.backend.modules.producer.application.exception;

import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre erro de persistência no módulo Producer.
 * Substitui RuntimeException genérica no adapter de infraestrutura.
 */
public class ProducerPersistenceException extends ProducerException {

    public ProducerPersistenceException(String errorCode, String message, Long producerId, Throwable cause) {
        super(errorCode, message, HttpStatus.INTERNAL_SERVER_ERROR, producerId, cause);
    }
}
