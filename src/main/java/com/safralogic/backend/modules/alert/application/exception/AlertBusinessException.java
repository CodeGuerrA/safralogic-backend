package com.safralogic.backend.modules.alert.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.alert.domain.enums.AlertErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public class AlertBusinessException extends BusinessException {

    private final AlertErrorCode alertErrorCode;

    public AlertBusinessException(AlertErrorCode errorCode, String message, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        this.alertErrorCode = errorCode;
    }
}
