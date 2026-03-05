package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class UserPasswordChangeRequiredException extends BusinessException {

    private static final String METADATA_USERNAME = "username";
    private final UserErrorCode userErrorCode;
    private final String username;

    public UserPasswordChangeRequiredException(UserErrorCode errorCode, String message, String username, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.PRECONDITION_REQUIRED);
        this.userErrorCode = errorCode;
        this.username = username;
        if (username != null) addMetadata(METADATA_USERNAME, username);
    }

    public UserPasswordChangeRequiredException(String message, String username, Throwable cause) {
        super(UserErrorCode.MANDATORY_PASSWORD_CHANGE.getMessageKey(), message, cause, HttpStatus.PRECONDITION_REQUIRED);
        this.userErrorCode = UserErrorCode.MANDATORY_PASSWORD_CHANGE;
        this.username = username;
        if (username != null) addMetadata(METADATA_USERNAME, username);
    }

    public UserPasswordChangeRequiredException(UserErrorCode errorCode, String message, String username) {
        super(errorCode.getMessageKey(), message, HttpStatus.PRECONDITION_REQUIRED);
        this.userErrorCode = errorCode;
        this.username = username;
        if (username != null) addMetadata(METADATA_USERNAME, username);
    }

    public UserPasswordChangeRequiredException(String message, String username) {
        super(UserErrorCode.MANDATORY_PASSWORD_CHANGE.getMessageKey(), message, HttpStatus.PRECONDITION_REQUIRED);
        this.userErrorCode = UserErrorCode.MANDATORY_PASSWORD_CHANGE;
        this.username = username;
        if (username != null) addMetadata(METADATA_USERNAME, username);
    }
}
