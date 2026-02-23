package com.safralogic.backend.modules.user.application.exception;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;

import org.springframework.http.HttpStatus;

// Exceção lançada quando ocorre falha relacionada a senha do usuário
public class UserPasswordException extends UserException {

    private final UserErrorCode userErrorCode;

    public UserPasswordException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST, email);
        this.userErrorCode = errorCode;
    }

    public UserPasswordException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST, email, cause);
        this.userErrorCode = errorCode;
    }

    public UserErrorCode getUserErrorCode() {
        return userErrorCode;
    }
}
