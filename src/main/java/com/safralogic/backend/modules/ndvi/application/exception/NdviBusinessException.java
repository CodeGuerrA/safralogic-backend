package com.safralogic.backend.modules.ndvi.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.ndvi.domain.enums.NdviErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public class NdviBusinessException extends BusinessException {

    private final NdviErrorCode ndviErrorCode;

    public NdviBusinessException(NdviErrorCode errorCode, String message) {
        super(errorCode.getMessageKey(), message,
                errorCode == NdviErrorCode.NDVI_TOO_MANY_REQUESTS ? HttpStatus.TOO_MANY_REQUESTS : HttpStatus.BAD_REQUEST);
        this.ndviErrorCode = errorCode;
    }
}
