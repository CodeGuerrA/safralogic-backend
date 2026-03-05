package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class UserPasswordException extends BusinessException {

    private static final String METADATA_EMAIL = "email";
    private final UserErrorCode userErrorCode;
    private final String email;

    public UserPasswordException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserPasswordException(String message, String email, Throwable cause) {
        super(UserErrorCode.INVALID_PASSWORD.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.INVALID_PASSWORD;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserPasswordException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserPasswordException(String message, String email) {
        super(UserErrorCode.INVALID_PASSWORD.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.INVALID_PASSWORD;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }
}
