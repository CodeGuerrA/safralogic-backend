package com.safralogic.backend.modules.user.application.validator;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.persistence.UserExistencePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserEmailValidator {

    private final UserExistencePort userExistencePort;

    public String validateEmail(String email) {
        if (userExistencePort.existsByEmail(email)) {
            log.warn("Validacao falhou: email ja cadastrado no sistema");
            throw new UserBusinessException(
                    UserErrorCode.EMAIL_ALREADY_EXISTS,
                    "Email já cadastrado no sistema",
                    email);
        } else {
            return email.trim().toLowerCase();
        }
    }
}
