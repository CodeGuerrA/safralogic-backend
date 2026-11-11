package com.safralogic.backend.modules.user.infrastructure.repository.adapter;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.persistence.UserExistencePort;
import com.safralogic.backend.modules.user.infrastructure.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RequiredArgsConstructor
@Component
@Slf4j
public class UserExistenceAdapter implements UserExistencePort {

    private final UserRepository userRepository;

    @Override
    public boolean existsByKeycloakId(String keycloakId) {
        log.debug("Verificando existência de usuário por keycloakId={}", keycloakId);
        try {
            return userRepository.existsById(keycloakId);
        } catch (DataAccessException e) {
            log.error("Erro ao verificar existência de usuário por keycloakId={}: {}", keycloakId, e.getMessage(), e);
            throw new UserBusinessException(UserErrorCode.USER_READ_FAILED,
                    "Erro técnico ao verificar existência de usuário por Keycloak ID", keycloakId, e);
        }
    }

    @Override
    public boolean existsByEmail(String email) {
        log.debug("Verificando existência de usuário por email={}", email);
        try {
            return userRepository.existsByEmailIncludingInactive(email);
        } catch (DataAccessException e) {
            // PII: e-mail só em debug, conforme Pilar 8 (o debug acima já o registra)
            log.error("Erro ao verificar existência de usuário por email: {}", e.getMessage(), e);
            throw new UserBusinessException(UserErrorCode.USER_READ_FAILED,
                    "Erro técnico ao verificar existência de usuário por email", email, e);
        }
    }

    @Override
    public boolean existsByUsername(String username) {
        log.debug("Verificando existência de usuário por username={}", username);
        try {
            return userRepository.existsByUsernameIncludingInactive(username);
        } catch (DataAccessException e) {
            // PII: username só em debug, conforme Pilar 8
            log.error("Erro ao verificar existência de usuário por username: {}", e.getMessage(), e);
            throw new UserBusinessException(UserErrorCode.USER_READ_FAILED,
                    "Erro técnico ao verificar existência de usuário por username", username, e);
        }
    }
}
