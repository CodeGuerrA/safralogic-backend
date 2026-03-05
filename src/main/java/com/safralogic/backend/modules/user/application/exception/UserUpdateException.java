package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class UserUpdateException extends BusinessException {

    private static final String METADATA_EMAIL = "email";
    private final UserErrorCode userErrorCode;
    private final String email;

    public UserUpdateException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserUpdateException(String message, String email, Throwable cause) {
        super(UserErrorCode.USER_UPDATE_FAILED.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.USER_UPDATE_FAILED;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserUpdateException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserUpdateException(String message, String email) {
        super(UserErrorCode.USER_UPDATE_FAILED.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.USER_UPDATE_FAILED;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }
}
