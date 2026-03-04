package com.safralogic.backend.modules.user.application.exception;
import com.safralogic.backend.shared.exception.BusinessException;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre falha ao realizar logout.
 */
public class LogoutException extends BusinessException {

    public LogoutException(String message) {
        super(UserErrorCode.LOGOUT_FAILED.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    public LogoutException(String message, Throwable cause) {
        super(UserErrorCode.LOGOUT_FAILED.getMessageKey(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
