package com.safralogic.backend.modules.user.application.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre falha na atualização de usuário.
 */
public class UserUpdateException extends BusinessException {

    private static final String METADATA_EMAIL = "email";
    private final UserErrorCode userErrorCode;

    public UserUpdateException(String message) {
        super(UserErrorCode.USER_UPDATE_FAILED.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.USER_UPDATE_FAILED;
    }

    public UserUpdateException(String message, String email) {
        super(UserErrorCode.USER_UPDATE_FAILED.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.USER_UPDATE_FAILED;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserUpdateException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserUpdateException(String message, String email, Throwable cause) {
        super(UserErrorCode.USER_UPDATE_FAILED.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.USER_UPDATE_FAILED;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserUpdateException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserErrorCode getUserErrorCode() {
        return userErrorCode;
    }
}
