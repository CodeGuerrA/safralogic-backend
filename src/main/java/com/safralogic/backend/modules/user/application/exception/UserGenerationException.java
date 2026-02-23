package com.safralogic.backend.modules.user.application.exception;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import org.springframework.http.HttpStatus;

public class UserGenerationException extends UserException {

    private final UserErrorCode userErrorCode;

    private static HttpStatus resolveStatus(UserErrorCode errorCode) {
        return HttpStatus.BAD_REQUEST;
    }

    public UserGenerationException(String message) {
        super(UserErrorCode.USER_GENERATION_FAILED.getMessageKey(), message,
                resolveStatus(UserErrorCode.USER_GENERATION_FAILED), (String) null);
        this.userErrorCode = UserErrorCode.USER_GENERATION_FAILED;
    }

    public UserGenerationException(UserErrorCode errorCode, String message) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode), (String) null);
        this.userErrorCode = errorCode;
    }

    public UserErrorCode getUserErrorCode() {
        return userErrorCode;
    }
}
