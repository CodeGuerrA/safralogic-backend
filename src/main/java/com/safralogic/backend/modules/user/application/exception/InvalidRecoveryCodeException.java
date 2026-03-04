package com.safralogic.backend.modules.user.application.exception;
import com.safralogic.backend.shared.exception.BusinessException;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando um código de recuperação é inválido.
 */
public class InvalidRecoveryCodeException extends BusinessException {

    public InvalidRecoveryCodeException(String email) {
        super(UserErrorCode.RECOVERY_CODE_INVALID.getMessageKey(),
                "Código de recuperação inválido ou expirado.",
                HttpStatus.BAD_REQUEST);
        addMetadata("email", email);
    }
}
