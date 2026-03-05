package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class InvalidRecoveryCodeException extends BusinessException {

    private static final String METADATA_EMAIL = "email";
    private final UserErrorCode userErrorCode;
    private final String email;

    public InvalidRecoveryCodeException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public InvalidRecoveryCodeException(String message, String email, Throwable cause) {
        super(UserErrorCode.RECOVERY_CODE_INVALID.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.RECOVERY_CODE_INVALID;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public InvalidRecoveryCodeException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public InvalidRecoveryCodeException(String message, String email) {
        super(UserErrorCode.RECOVERY_CODE_INVALID.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.RECOVERY_CODE_INVALID;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }
}
