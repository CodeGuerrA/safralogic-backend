package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class AuthenticationException extends BusinessException {

    private static final String METADATA_EMAIL = "email";
    private final UserErrorCode userErrorCode;
    private final String email;

    public AuthenticationException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.UNAUTHORIZED);
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public AuthenticationException(String message, String email, Throwable cause) {
        super(UserErrorCode.AUTHENTICATION_FAILED.getMessageKey(), message, cause, HttpStatus.UNAUTHORIZED);
        this.userErrorCode = UserErrorCode.AUTHENTICATION_FAILED;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public AuthenticationException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.UNAUTHORIZED);
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public AuthenticationException(String message, String email) {
        super(UserErrorCode.AUTHENTICATION_FAILED.getMessageKey(), message, HttpStatus.UNAUTHORIZED);
        this.userErrorCode = UserErrorCode.AUTHENTICATION_FAILED;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }
}
