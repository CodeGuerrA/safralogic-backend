package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class UserNotFoundException extends BusinessException {

    private static final String METADATA_USER_ID = "userId";
    private static final String METADATA_EMAIL = "email";
    
    private final UserErrorCode userErrorCode;
    private final Long userId;
    private final String email;

    // Constructors for userId
    public UserNotFoundException(UserErrorCode errorCode, String message, Long userId, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.userErrorCode = errorCode;
        this.userId = userId;
        this.email = null;
        if (userId != null) addMetadata(METADATA_USER_ID, userId);
    }

    public UserNotFoundException(String message, Long userId, Throwable cause) {
        super(UserErrorCode.USER_NOT_FOUND.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.userErrorCode = UserErrorCode.USER_NOT_FOUND;
        this.userId = userId;
        this.email = null;
        if (userId != null) addMetadata(METADATA_USER_ID, userId);
    }

    public UserNotFoundException(UserErrorCode errorCode, String message, Long userId) {
        super(errorCode.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.userErrorCode = errorCode;
        this.userId = userId;
        this.email = null;
        if (userId != null) addMetadata(METADATA_USER_ID, userId);
    }

    public UserNotFoundException(String message, Long userId) {
        super(UserErrorCode.USER_NOT_FOUND.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.userErrorCode = UserErrorCode.USER_NOT_FOUND;
        this.userId = userId;
        this.email = null;
        if (userId != null) addMetadata(METADATA_USER_ID, userId);
    }

    // Constructors for email
    public UserNotFoundException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.userErrorCode = errorCode;
        this.userId = null;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserNotFoundException(String message, String email, Throwable cause) {
        super(UserErrorCode.USER_NOT_FOUND.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.userErrorCode = UserErrorCode.USER_NOT_FOUND;
        this.userId = null;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserNotFoundException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.userErrorCode = errorCode;
        this.userId = null;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserNotFoundException(String message, String email) {
        super(UserErrorCode.USER_NOT_FOUND.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.userErrorCode = UserErrorCode.USER_NOT_FOUND;
        this.userId = null;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }
}
