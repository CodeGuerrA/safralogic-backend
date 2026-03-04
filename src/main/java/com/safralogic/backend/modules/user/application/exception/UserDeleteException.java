package com.safralogic.backend.modules.user.application.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre falha na exclusão de usuário.
 */
public class UserDeleteException extends BusinessException {

    private static final String METADATA_EMAIL = "email";
    private final UserErrorCode userErrorCode;

    private static HttpStatus resolveStatus(UserErrorCode errorCode) {
        if (errorCode == UserErrorCode.USER_NOT_FOUND) {
            return HttpStatus.NOT_FOUND;
        }
        return HttpStatus.CONFLICT;
    }

    public UserDeleteException(String message) {
        super(UserErrorCode.USER_DELETION_FAILED.getMessageKey(), message, resolveStatus(UserErrorCode.USER_DELETION_FAILED));
        this.userErrorCode = UserErrorCode.USER_DELETION_FAILED;
    }

    public UserDeleteException(String message, String email) {
        super(UserErrorCode.USER_DELETION_FAILED.getMessageKey(), message, resolveStatus(UserErrorCode.USER_DELETION_FAILED));
        this.userErrorCode = UserErrorCode.USER_DELETION_FAILED;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserDeleteException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserDeleteException(String message, String email, Throwable cause) {
        super(UserErrorCode.USER_DELETION_FAILED.getMessageKey(), message, cause, resolveStatus(UserErrorCode.USER_DELETION_FAILED));
        this.userErrorCode = UserErrorCode.USER_DELETION_FAILED;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserDeleteException(String message, Long userId, Throwable cause) {
        super(UserErrorCode.USER_DELETION_FAILED.getMessageKey(), message, cause, resolveStatus(UserErrorCode.USER_DELETION_FAILED));
        this.userErrorCode = UserErrorCode.USER_DELETION_FAILED;
        addMetadata("userId", userId);
    }

    public UserDeleteException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserDeleteException(UserErrorCode errorCode, String message, Long userId, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        addMetadata("userId", userId);
    }

    public UserErrorCode getUserErrorCode() {
        return userErrorCode;
    }
}
