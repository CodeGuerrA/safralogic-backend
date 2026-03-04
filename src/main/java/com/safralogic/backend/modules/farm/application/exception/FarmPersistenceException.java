package com.safralogic.backend.modules.farm.application.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre erro de persistência no módulo Farm.
 */
public class FarmPersistenceException extends BusinessException {

    public FarmPersistenceException(String errorCode, String message, Long farmId, Throwable cause) {
        super(errorCode, message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        if (farmId != null) {
            addMetadata("farmId", farmId);
        }
    }
}
