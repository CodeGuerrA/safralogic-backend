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
            case CYCLE_CREATE_FAILED, CYCLE_READ_FAILED -> HttpStatus.INTERNAL_SERVER_ERROR;
            case CYCLE_ACTIVE_ALREADY_EXISTS, CYCLE_ALREADY_COMPLETED, CYCLE_CONCURRENT_MODIFICATION -> HttpStatus.CONFLICT;
            // 422, como OPERATION_CYCLE_COMPLETED: o mesmo caso responde igual em todo o sistema.
            case CYCLE_FIELD_HAS_NO_CROP, CYCLE_READ_ONLY -> HttpStatus.UNPROCESSABLE_ENTITY;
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
