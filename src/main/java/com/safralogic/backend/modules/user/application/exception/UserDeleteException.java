package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class UserDeleteException extends BusinessException {

    private static final String METADATA_USER_ID = "userId";
    private static final String METADATA_EMAIL = "email";
    
    private final UserErrorCode userErrorCode;
    private final Long userId;
    private final String email;

    private static HttpStatus resolveStatus(UserErrorCode errorCode) {
        return errorCode == UserErrorCode.USER_NOT_FOUND ? HttpStatus.NOT_FOUND : HttpStatus.CONFLICT;
    }

    // Constructors for userId
    public UserDeleteException(UserErrorCode errorCode, String message, Long userId, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        this.userId = userId;
        this.email = null;
        if (userId != null) addMetadata(METADATA_USER_ID, userId);
    }

    public UserDeleteException(String message, Long userId, Throwable cause) {
        super(UserErrorCode.USER_DELETION_FAILED.getMessageKey(), message, cause, resolveStatus(UserErrorCode.USER_DELETION_FAILED));
        this.userErrorCode = UserErrorCode.USER_DELETION_FAILED;
        this.userId = userId;
        this.email = null;
        if (userId != null) addMetadata(METADATA_USER_ID, userId);
    }

    public UserDeleteException(UserErrorCode errorCode, String message, Long userId) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        this.userId = userId;
        this.email = null;
        if (userId != null) addMetadata(METADATA_USER_ID, userId);
    }

    public UserDeleteException(String message, Long userId) {
        super(UserErrorCode.USER_DELETION_FAILED.getMessageKey(), message, resolveStatus(UserErrorCode.USER_DELETION_FAILED));
        this.userErrorCode = UserErrorCode.USER_DELETION_FAILED;
        this.userId = userId;
        this.email = null;
        if (userId != null) addMetadata(METADATA_USER_ID, userId);
    }

    // Constructors for email
    public UserDeleteException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        this.userId = null;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserDeleteException(String message, String email, Throwable cause) {
        super(UserErrorCode.USER_DELETION_FAILED.getMessageKey(), message, cause, resolveStatus(UserErrorCode.USER_DELETION_FAILED));
        this.userErrorCode = UserErrorCode.USER_DELETION_FAILED;
        this.userId = null;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserDeleteException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        this.userId = null;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserDeleteException(String message, String email) {
        super(UserErrorCode.USER_DELETION_FAILED.getMessageKey(), message, resolveStatus(UserErrorCode.USER_DELETION_FAILED));
        this.userErrorCode = UserErrorCode.USER_DELETION_FAILED;
        this.userId = null;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }
}
