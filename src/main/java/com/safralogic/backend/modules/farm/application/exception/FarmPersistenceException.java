package com.safralogic.backend.modules.farm.application.exception;

import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre erro de persistência no módulo Farm.
 * Substitui RuntimeException genérica no adapter de infraestrutura.
 */
public class FarmPersistenceException extends FarmException {

    public FarmPersistenceException(String errorCode, String message, Long farmId, Throwable cause) {
        super(errorCode, message, HttpStatus.INTERNAL_SERVER_ERROR, farmId, cause);
    }
}
