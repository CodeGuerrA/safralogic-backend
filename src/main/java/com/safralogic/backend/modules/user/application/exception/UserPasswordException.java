package com.safralogic.backend.modules.user.application.exception;
import com.safralogic.backend.shared.exception.BusinessException;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre falha relacionada a senha do usuário.
 */
public class UserPasswordException extends BusinessException {

    private final UserErrorCode userErrorCode;

    public UserPasswordException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        addMetadata("email", email);
    }

    public UserPasswordException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        addMetadata("email", email);
    }

    public UserErrorCode getUserErrorCode() {
        return userErrorCode;
    }
}
