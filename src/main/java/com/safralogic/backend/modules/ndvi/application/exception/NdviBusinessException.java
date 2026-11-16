package com.safralogic.backend.modules.ndvi.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.ndvi.domain.enums.NdviErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public class NdviBusinessException extends BusinessException {

    private final NdviErrorCode ndviErrorCode;

    public NdviBusinessException(NdviErrorCode errorCode, String message) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.ndviErrorCode = errorCode;
    }
}
