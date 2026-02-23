package com.safralogic.backend.modules.user.application.validator;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.exception.UserCreationException;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.persistence.UserExistencePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserEmailValidator {

    private final UserExistencePort userExistencePort;

    public void validateEmailNotExists(String normalizedEmail) {
        if (userExistencePort.existsByEmail(normalizedEmail)) {
            log.warn("Validacao falhou: email ja cadastrado no sistema");
            throw new UserCreationException(
                    UserErrorCode.EMAIL_ALREADY_EXISTS,
                    "Email já cadastrado no sistema",
                    normalizedEmail);
        }
    }
}
