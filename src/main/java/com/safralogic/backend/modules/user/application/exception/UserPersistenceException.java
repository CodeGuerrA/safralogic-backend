package com.safralogic.backend.modules.user.application.exception;
import com.safralogic.backend.shared.exception.BusinessException;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Exceção de domínio para erros de persistência de usuários.
 * Encapsula exceções de infraestrutura (como DataAccessException)
 * para manter o domínio agnóstico a frameworks.
 */
@Getter
public class UserPersistenceException extends BusinessException {

    private final UserErrorCode userErrorCode;
    private final String email;

    public UserPersistenceException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata("email", email);
    }

    public UserPersistenceException(String message, String email, Throwable cause) {
        super(UserErrorCode.USER_UPDATE_FAILED.getMessageKey(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        this.userErrorCode = UserErrorCode.USER_UPDATE_FAILED;
        this.email = email;
        addMetadata("email", email);
    }

    public UserPersistenceException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata("email", email);
    }

    public UserPersistenceException(String message, String email) {
        super(UserErrorCode.USER_UPDATE_FAILED.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.userErrorCode = UserErrorCode.USER_UPDATE_FAILED;
        this.email = email;
        addMetadata("email", email);
    }
}
