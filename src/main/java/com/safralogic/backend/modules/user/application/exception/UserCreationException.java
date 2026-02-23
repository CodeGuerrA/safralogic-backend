package com.safralogic.backend.modules.user.application.exception;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;

// Exceção lançada quando ocorre falha na criação de usuário
import org.springframework.http.HttpStatus;

public class UserCreationException extends UserException {

    private final UserErrorCode userErrorCode;

    private static HttpStatus resolveStatus(UserErrorCode errorCode) {
        if (errorCode == UserErrorCode.EMAIL_ALREADY_EXISTS) {
            return HttpStatus.CONFLICT;
        }
        return HttpStatus.BAD_REQUEST;
    }

    public UserCreationException(String message) {
        super(UserErrorCode.USER_CREATION_FAILED.getMessageKey(), message,
                resolveStatus(UserErrorCode.USER_CREATION_FAILED), (String) null);
        this.userErrorCode = UserErrorCode.USER_CREATION_FAILED;
    }

    public UserCreationException(String message, String email) {
        super(UserErrorCode.USER_CREATION_FAILED.getMessageKey(), message,
                resolveStatus(UserErrorCode.USER_CREATION_FAILED), email);
        this.userErrorCode = UserErrorCode.USER_CREATION_FAILED;
    }

    public UserCreationException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode), email);
        this.userErrorCode = errorCode;
    }

    public UserCreationException(String message, String email, Throwable cause) {
        super(UserErrorCode.USER_CREATION_FAILED.getMessageKey(), message,
                resolveStatus(UserErrorCode.USER_CREATION_FAILED), email, cause);
        this.userErrorCode = UserErrorCode.USER_CREATION_FAILED;
    }

    public UserCreationException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode), email, cause);
        this.userErrorCode = errorCode;
    }

    public UserErrorCode getUserErrorCode() {
        return userErrorCode;
    }
}
