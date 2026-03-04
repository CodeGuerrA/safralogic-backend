package com.safralogic.backend.modules.user.application.exception;
import com.safralogic.backend.shared.exception.BusinessException;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre falha na geração de dados de usuário.
 */
public class UserGenerationException extends BusinessException {

    private final UserErrorCode userErrorCode;

    private static HttpStatus resolveStatus(UserErrorCode errorCode) {
        return HttpStatus.BAD_REQUEST;
    }

    public UserGenerationException(String message) {
        super(UserErrorCode.USER_GENERATION_FAILED.getMessageKey(), message, resolveStatus(UserErrorCode.USER_GENERATION_FAILED));
        this.userErrorCode = UserErrorCode.USER_GENERATION_FAILED;
    }

    public UserGenerationException(UserErrorCode errorCode, String message) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
    }

    public UserErrorCode getUserErrorCode() {
        return userErrorCode;
    }
}
