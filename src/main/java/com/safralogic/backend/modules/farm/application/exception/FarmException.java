package com.safralogic.backend.modules.farm.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção base abstrata para todas as exceções do módulo Farm.
 * Subclasses definem seus próprios contextos específicos.
 */
@Getter
public abstract class FarmException extends BusinessException {

    private final Long farmId;

    protected FarmException(String errorCode, String message, HttpStatus httpStatus, Long farmId) {
        super(errorCode, message, httpStatus);
        this.farmId = farmId;
        if (farmId != null) {
            addMetadata("farmId", farmId);
        }
    }

    protected FarmException(String errorCode, String message, HttpStatus httpStatus, Long farmId,
            Throwable cause) {
        super(errorCode, message, cause, httpStatus);
        this.farmId = farmId;
        if (farmId != null) {
            addMetadata("farmId", farmId);
        }
    }
}
