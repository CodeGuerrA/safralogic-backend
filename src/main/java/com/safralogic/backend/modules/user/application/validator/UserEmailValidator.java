package com.safralogic.backend.modules.user.application.validator;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.persistence.UserExistencePort;
import com.safralogic.backend.modules.user.domain.service.EmailNormalizer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserEmailValidator {

    private final UserExistencePort userExistencePort;

    /* Normaliza antes de consultar: com espaço em volta, a consulta não achava o e-mail já cadastrado. */
    public String validateEmail(String email) {
        String normalizedEmail = EmailNormalizer.normalize(email);
        if (userExistencePort.existsByEmail(normalizedEmail)) {
            log.warn("Validacao falhou: email ja cadastrado no sistema");
            throw new UserBusinessException(
                    UserErrorCode.EMAIL_ALREADY_EXISTS,
                    "Email já cadastrado no sistema",
                    normalizedEmail);
        }
        return normalizedEmail;
    }
}
