package com.safralogic.backend.modules.user.application.exception;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;

import org.springframework.http.HttpStatus;

// Exceção lançada quando ocorre falha na exclusão de usuário
public class UserDeleteException extends UserException {

    private final UserErrorCode userErrorCode;

    private static HttpStatus resolveStatus(UserErrorCode errorCode) {
        if (errorCode == UserErrorCode.USER_NOT_FOUND) {
            return HttpStatus.NOT_FOUND;
        }
        return HttpStatus.CONFLICT;
    }

    public UserDeleteException(String message) {
        super(UserErrorCode.USER_DELETION_FAILED.getMessageKey(), message,
                resolveStatus(UserErrorCode.USER_DELETION_FAILED), (String) null);
        this.userErrorCode = UserErrorCode.USER_DELETION_FAILED;
    }

    public UserDeleteException(String message, String email) {
        super(UserErrorCode.USER_DELETION_FAILED.getMessageKey(), message,
                resolveStatus(UserErrorCode.USER_DELETION_FAILED), email);
        this.userErrorCode = UserErrorCode.USER_DELETION_FAILED;
    }

    public UserDeleteException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode), email);
        this.userErrorCode = errorCode;
    }

    public UserDeleteException(String message, String email, Throwable cause) {
        super(UserErrorCode.USER_DELETION_FAILED.getMessageKey(), message,
                resolveStatus(UserErrorCode.USER_DELETION_FAILED), email, cause);
        this.userErrorCode = UserErrorCode.USER_DELETION_FAILED;
    }

    public UserDeleteException(String message, Long userId, Throwable cause) {
        super(UserErrorCode.USER_DELETION_FAILED.getMessageKey(), message,
                resolveStatus(UserErrorCode.USER_DELETION_FAILED), userId, cause);
        this.userErrorCode = UserErrorCode.USER_DELETION_FAILED;
    }

    public UserDeleteException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode), email, cause);
        this.userErrorCode = errorCode;
    }

    public UserDeleteException(UserErrorCode errorCode, String message, Long userId, Throwable cause) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode), userId, cause);
        this.userErrorCode = errorCode;
    }

    public UserErrorCode getUserErrorCode() {
        return userErrorCode;
    }
}
