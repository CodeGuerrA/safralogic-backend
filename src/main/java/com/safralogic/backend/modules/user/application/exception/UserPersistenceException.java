package com.safralogic.backend.modules.user.application.exception;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;

import lombok.Getter;

import org.springframework.http.HttpStatus;

/**
 * Exceção de domínio para erros de persistência de usuários.
 * Encapsula exceções de infraestrutura (como DataAccessException)
 * para manter o domínio agnóstico a frameworks.
 */
@Getter
public class UserPersistenceException extends UserException {

    private final UserErrorCode userErrorCode;

    // Construtor principal permitindo código de erro específico
    public UserPersistenceException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR, email,
                cause);
        this.userErrorCode = errorCode;
    }

    // Construtor para erro genérico (assume UPDATE como default para
    // retrocompatibilidade)
    public UserPersistenceException(String message, String email, Throwable cause) {
        super(UserErrorCode.USER_UPDATE_FAILED.getMessageKey(), message,
                HttpStatus.INTERNAL_SERVER_ERROR, email, cause);
        this.userErrorCode = UserErrorCode.USER_UPDATE_FAILED;
    }

    // Construtor com código de erro e sem causa
    public UserPersistenceException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR, email);
        this.userErrorCode = errorCode;
    }

    // Construtor simples (assume UPDATE como default)
    public UserPersistenceException(String message, String email) {
        super(UserErrorCode.USER_UPDATE_FAILED.getMessageKey(), message,
                HttpStatus.INTERNAL_SERVER_ERROR, email);
        this.userErrorCode = UserErrorCode.USER_UPDATE_FAILED;
    }
}
