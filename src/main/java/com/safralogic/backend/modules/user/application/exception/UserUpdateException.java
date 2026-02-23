package com.safralogic.backend.modules.user.application.exception;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;

import org.springframework.http.HttpStatus;

// Exceção lançada quando ocorre falha na atualização de usuário
public class UserUpdateException extends UserException {

    private final UserErrorCode userErrorCode;

    public UserUpdateException(String message) {
        super(UserErrorCode.USER_UPDATE_FAILED.getMessageKey(), message,
                HttpStatus.BAD_REQUEST, (String) null);
        this.userErrorCode = UserErrorCode.USER_UPDATE_FAILED;
    }

    public UserUpdateException(String message, String email) {
        super(UserErrorCode.USER_UPDATE_FAILED.getMessageKey(), message,
                HttpStatus.BAD_REQUEST, email);
        this.userErrorCode = UserErrorCode.USER_UPDATE_FAILED;
    }

    public UserUpdateException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST, email);
        this.userErrorCode = errorCode;
    }

    public UserUpdateException(String message, String email, Throwable cause) {
        super(UserErrorCode.USER_UPDATE_FAILED.getMessageKey(), message,
                HttpStatus.BAD_REQUEST, email, cause);
        this.userErrorCode = UserErrorCode.USER_UPDATE_FAILED;
    }

    public UserUpdateException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST, email, cause);
        this.userErrorCode = errorCode;
    }

    public UserErrorCode getUserErrorCode() {
        return userErrorCode;
    }
}
