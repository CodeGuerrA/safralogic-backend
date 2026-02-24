package com.safralogic.backend.modules.ai.infrastructure.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public abstract class AiException extends BusinessException {

    protected AiException(String errorCode, String message, HttpStatus httpStatus) {
        super(errorCode, message, httpStatus);
    }

    protected AiException(String errorCode, String message, HttpStatus httpStatus, Throwable cause) {
        super(errorCode, message, cause, httpStatus);
    }
}
