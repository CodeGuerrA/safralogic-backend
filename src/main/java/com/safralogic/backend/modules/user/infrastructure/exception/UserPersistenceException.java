package com.safralogic.backend.modules.user.infrastructure.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção de domínio para erros de persistência de usuários.
 */
@Getter
public class UserPersistenceException extends BusinessException {

    private static final String METADATA_EMAIL = "email";
    private final UserErrorCode userErrorCode;
    private final String email;

    public UserPersistenceException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserPersistenceException(String message, String email, Throwable cause) {
        super(UserErrorCode.USER_UPDATE_FAILED.getMessageKey(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        this.userErrorCode = UserErrorCode.USER_UPDATE_FAILED;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserPersistenceException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserPersistenceException(String message, String email) {
        super(UserErrorCode.USER_UPDATE_FAILED.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.userErrorCode = UserErrorCode.USER_UPDATE_FAILED;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }
}
