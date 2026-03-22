package com.safralogic.backend.modules.cycle.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public class CycleNotFoundException extends BusinessException {

    private final Long cycleId;

    public CycleNotFoundException(CycleErrorCode errorCode, String message, Long cycleId) {
        super(errorCode.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.cycleId = cycleId;
        if (cycleId != null) {
            addMetadata("cycleId", cycleId);
        }
    }
}
