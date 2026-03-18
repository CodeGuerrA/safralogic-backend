package com.safralogic.backend.modules.cycle.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public class CycleBusinessException extends BusinessException {

    private final CycleErrorCode cycleErrorCode;

    private static HttpStatus resolveStatus(CycleErrorCode errorCode) {
        return switch (errorCode) {
            case CYCLE_PERSISTENCE_ERROR -> HttpStatus.INTERNAL_SERVER_ERROR;
            case CYCLE_ACTIVE_ALREADY_EXISTS, CYCLE_ALREADY_COMPLETED -> HttpStatus.CONFLICT;
            case CYCLE_INVALID_DATE -> HttpStatus.BAD_REQUEST;
            case CYCLE_FIELD_HAS_NO_CROP -> HttpStatus.UNPROCESSABLE_ENTITY;
            default -> HttpStatus.BAD_REQUEST;
        };
    }

    public CycleBusinessException(CycleErrorCode errorCode, String message) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.cycleErrorCode = errorCode;
    }

    public CycleBusinessException(CycleErrorCode errorCode, String message, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.cycleErrorCode = errorCode;
    }
}
