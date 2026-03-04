package com.safralogic.backend.modules.user.application.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre falha na criação de usuário.
 */
public class UserCreationException extends BusinessException {

    private static final String METADATA_EMAIL = "email";
    private final UserErrorCode userErrorCode;

    private static HttpStatus resolveStatus(UserErrorCode errorCode) {
        if (errorCode == UserErrorCode.EMAIL_ALREADY_EXISTS) {
            return HttpStatus.CONFLICT;
        }
        return HttpStatus.BAD_REQUEST;
    }

    public UserCreationException(String message) {
        super(UserErrorCode.USER_CREATION_FAILED.getMessageKey(), message, resolveStatus(UserErrorCode.USER_CREATION_FAILED));
        this.userErrorCode = UserErrorCode.USER_CREATION_FAILED;
    }

    public UserCreationException(String message, String email) {
        super(UserErrorCode.USER_CREATION_FAILED.getMessageKey(), message, resolveStatus(UserErrorCode.USER_CREATION_FAILED));
        this.userErrorCode = UserErrorCode.USER_CREATION_FAILED;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserCreationException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserCreationException(String message, String email, Throwable cause) {
        super(UserErrorCode.USER_CREATION_FAILED.getMessageKey(), message, cause, resolveStatus(UserErrorCode.USER_CREATION_FAILED));
        this.userErrorCode = UserErrorCode.USER_CREATION_FAILED;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserCreationException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserErrorCode getUserErrorCode() {
        return userErrorCode;
    }
}
