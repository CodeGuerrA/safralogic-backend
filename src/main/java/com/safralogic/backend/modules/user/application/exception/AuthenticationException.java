package com.safralogic.backend.modules.user.application.exception;

/**
 * Exceção lançada quando ocorre falha na autenticação.
 */
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public class AuthenticationException extends BusinessException {

    public AuthenticationException(String message) {
        super(UserErrorCode.AUTHENTICATION_FAILED.getMessageKey(), message, HttpStatus.UNAUTHORIZED);
    }

    public AuthenticationException(String message, HttpStatus status) {
        super(UserErrorCode.AUTHENTICATION_FAILED.getMessageKey(), message, status);
    }

    public AuthenticationException(String message, Throwable cause) {
        super(UserErrorCode.AUTHENTICATION_FAILED.getMessageKey(), message, cause, HttpStatus.UNAUTHORIZED);
    }

    public AuthenticationException(String message, Throwable cause, HttpStatus status) {
        super(UserErrorCode.AUTHENTICATION_FAILED.getMessageKey(), message, cause, status);
    }
}
