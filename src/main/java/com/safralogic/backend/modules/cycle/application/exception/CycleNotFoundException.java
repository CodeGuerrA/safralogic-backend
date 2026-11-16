package com.safralogic.backend.modules.cycle.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public class CycleNotFoundException extends BusinessException {

    private final Long cycleId;

    private static HttpStatus resolveStatus(CycleErrorCode errorCode) {
        // CYCLE_NOT_FOUND também é 404: com 400, a safra inexistente (400) e a de outro dono (404) se distinguiam.
        if (errorCode == CycleErrorCode.CYCLE_NOT_FOUND_BY_FIELD_ID || errorCode == CycleErrorCode.CYCLE_NOT_FOUND) {
            return HttpStatus.NOT_FOUND;
        }
        return HttpStatus.BAD_REQUEST;
    }

    public CycleNotFoundException(CycleErrorCode errorCode, String message, Long cycleId) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.cycleId = cycleId;
    }
}
