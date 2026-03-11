package com.safralogic.backend.modules.user.application.validator;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.persistence.UserExistencePort;
import com.safralogic.backend.modules.user.domain.service.EmailNormalizer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class EmailUpdateValidator {

    private final UserExistencePort userExistencePort;

    public void validate(User currentUser, String newEmail) {
        String normalizedEmail = EmailNormalizer.normalize(newEmail);

        if (currentUser.getEmail().equals(normalizedEmail)) {
            log.warn("Validacao falhou: email inalterado para userId={}", currentUser.getKeycloakId());
            throw new UserBusinessException(
                    UserErrorCode.EMAIL_UNCHANGED,
                    "O novo email é igual ao email atual",
                    normalizedEmail);
        }

        if (userExistencePort.existsByEmail(normalizedEmail)) {
            log.warn("Validacao falhou: email ja cadastrado no sistema");
            throw new UserBusinessException(
                    UserErrorCode.EMAIL_ALREADY_EXISTS,
                    "Email já cadastrado no sistema",
                    normalizedEmail);
        }
    }
}
