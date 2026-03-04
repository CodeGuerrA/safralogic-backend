package com.safralogic.backend.modules.user.application.exception;
import com.safralogic.backend.shared.exception.BusinessException;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando a alteração de senha é obrigatória.
 */
public class UserPasswordChangeRequiredException extends BusinessException {

    public UserPasswordChangeRequiredException(String message, String username) {
        super(UserErrorCode.MANDATORY_PASSWORD_CHANGE.getMessageKey(), message, HttpStatus.PRECONDITION_REQUIRED);
        addMetadata("username", username);
    }
}
