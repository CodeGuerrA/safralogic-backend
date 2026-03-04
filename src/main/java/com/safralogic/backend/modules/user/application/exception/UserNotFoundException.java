package com.safralogic.backend.modules.user.application.exception;
import com.safralogic.backend.shared.exception.BusinessException;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando um usuário não é encontrado.
 */
public class UserNotFoundException extends BusinessException {

    public UserNotFoundException(Long userId) {
        super(UserErrorCode.USER_NOT_FOUND.getMessageKey(), "Usuario nao encontrado", HttpStatus.NOT_FOUND);
        if (userId != null) {
            addMetadata("userId", userId);
        }
    }

    public UserNotFoundException(String email) {
        super(UserErrorCode.USER_NOT_FOUND.getMessageKey(), "Usuario nao encontrado", HttpStatus.NOT_FOUND);
        if (email != null) {
            addMetadata("email", email);
        }
    }
}
