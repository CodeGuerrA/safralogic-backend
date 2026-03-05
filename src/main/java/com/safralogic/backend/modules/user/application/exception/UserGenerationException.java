package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class UserGenerationException extends BusinessException {

    private static final String METADATA_DETAILS = "details";
    private final UserErrorCode userErrorCode;
    private final String details;

    public UserGenerationException(UserErrorCode errorCode, String message, String details, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.details = details;
        if (details != null) {
            addMetadata(METADATA_DETAILS, details);
        }
    }

    public UserGenerationException(String message, String details, Throwable cause) {
        super(UserErrorCode.USER_GENERATION_FAILED.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.USER_GENERATION_FAILED;
        this.details = details;
        if (details != null) {
            addMetadata(METADATA_DETAILS, details);
        }
    }

    public UserGenerationException(UserErrorCode errorCode, String message, String details) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.details = details;
        if (details != null) {
            addMetadata(METADATA_DETAILS, details);
        }
    }

    public UserGenerationException(String message, String details) {
        super(UserErrorCode.USER_GENERATION_FAILED.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.USER_GENERATION_FAILED;
        this.details = details;
        if (details != null) {
            addMetadata(METADATA_DETAILS, details);
        }
    }
}
