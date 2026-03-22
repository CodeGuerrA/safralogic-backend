package com.safralogic.backend.modules.cycle.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public class CycleNotFoundException extends BusinessException {

    private final Long cycleId;

    private static HttpStatus resolveStatus(CycleErrorCode errorCode) {
        switch (errorCode) {
            case CYCLE_NOT_FOUND_BY_FIELD_ID:
                return HttpStatus.NOT_FOUND;
            default:
                return HttpStatus.BAD_REQUEST;
        }
    }

    public CycleNotFoundException(CycleErrorCode errorCode, String message, Long cycleId) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.cycleId = cycleId;
        if (cycleId != null) {
            addMetadata("cycleId", cycleId);
        }
    }
}
