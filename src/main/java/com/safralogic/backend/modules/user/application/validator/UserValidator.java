package com.safralogic.backend.modules.user.application.validator;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.exception.UserNotFoundException;
import com.safralogic.backend.modules.user.domain.port.persistence.UserExistencePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserValidator {

    private final UserExistencePort userExistencePort;

    /**
     * Valida se um usuário existe pelo Keycloak ID.
     * Lança exceção se não encontrado.
     *
     * @param userId Keycloak ID do usuário
     * @throws UserNotFoundException se o usuário não existir
     */
    public void validateExistence(String userId) {
        log.debug("Validando existência do usuário: {}", userId);
        if (!userExistencePort.existsByKeycloakId(userId)) {
            throw new UserNotFoundException(UserErrorCode.USER_NOT_FOUND, "Usuario nao encontrado", userId);
        }
    }
}
