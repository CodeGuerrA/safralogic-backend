package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class UserCreationException extends BusinessException {

    private static final String METADATA_EMAIL = "email";
    private final UserErrorCode userErrorCode;
    private final String email;

    private static HttpStatus resolveStatus(UserErrorCode errorCode) {
        return errorCode == UserErrorCode.EMAIL_ALREADY_EXISTS ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST;
    }

    public UserCreationException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserCreationException(String message, String email, Throwable cause) {
        super(UserErrorCode.USER_CREATION_FAILED.getMessageKey(), message, cause, resolveStatus(UserErrorCode.USER_CREATION_FAILED));
        this.userErrorCode = UserErrorCode.USER_CREATION_FAILED;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserCreationException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserCreationException(String message, String email) {
        super(UserErrorCode.USER_CREATION_FAILED.getMessageKey(), message, resolveStatus(UserErrorCode.USER_CREATION_FAILED));
        this.userErrorCode = UserErrorCode.USER_CREATION_FAILED;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }
}
