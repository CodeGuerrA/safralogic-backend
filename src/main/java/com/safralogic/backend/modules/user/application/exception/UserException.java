package com.safralogic.backend.modules.user.application.exception;

import com.safralogic.backend.shared.exception.BusinessException;

import org.springframework.http.HttpStatus;

import lombok.Getter;

@Getter
public abstract class UserException extends BusinessException {

    private final Long userId;
    private final String email;

    protected UserException(String errorCode, String message, HttpStatus httpStatus, Long userId) {
        super(errorCode, message, httpStatus);
        this.userId = userId;
        this.email = null;
        if (userId != null) {
            addMetadata("userId", userId);
        }
    }

    protected UserException(String errorCode, String message, HttpStatus httpStatus, String email) {
        super(errorCode, message, httpStatus);
        this.userId = null;
        this.email = email;
        if (email != null) {
            addMetadata("email", email);
        }
    }

    protected UserException(String errorCode, String message, HttpStatus httpStatus, Long userId, Throwable cause) {
        super(errorCode, message, cause, httpStatus);
        this.userId = userId;
        this.email = null;
        if (userId != null) {
            addMetadata("userId", userId);
        }
    }

    protected UserException(String errorCode, String message, HttpStatus httpStatus, String email, Throwable cause) {
        super(errorCode, message, cause, httpStatus);
        this.userId = null;
        this.email = email;
        if (email != null) {
            addMetadata("email", email);
        }
    }

}
