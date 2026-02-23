package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;

public class InvalidRecoveryCodeException extends UserException {
    public InvalidRecoveryCodeException(String email) {
        super(UserErrorCode.RECOVERY_CODE_INVALID.getMessageKey(),
                "Código de recuperação inválido ou expirado.",
                HttpStatus.BAD_REQUEST, email);
    }
}
