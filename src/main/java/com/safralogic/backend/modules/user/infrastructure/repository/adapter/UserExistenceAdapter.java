package com.safralogic.backend.modules.user.infrastructure.repository.adapter;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.persistence.UserExistencePort;
import com.safralogic.backend.modules.user.infrastructure.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserExistenceAdapter implements UserExistencePort {

    private final UserRepository userRepository;

    @Override
    public boolean existsByKeycloakId(String keycloakId) {
        log.debug("Verificando existencia por keycloakId={}", keycloakId);
        try {
            return userRepository.existsById(keycloakId);
        } catch (DataAccessException e) {
            log.error("Erro ao verificar existencia por keycloakId={}: {}", keycloakId, e.getMessage(), e);
            throw new UserBusinessException(UserErrorCode.USER_UPDATE_FAILED, "Erro ao verificar existência de usuário por Keycloak ID", keycloakId, e);
        }
    }

    @Override
    public boolean existsByEmail(String email) {
        log.debug("Verificando existencia por email");
        try {
            return userRepository.existsByEmail(email);
        } catch (DataAccessException e) {
            log.error("Erro ao verificar existencia por email: {}", e.getMessage(), e);
            throw new UserBusinessException(UserErrorCode.USER_UPDATE_FAILED, "Erro ao verificar existência de usuário por email", email, e);
        }
    }

    @Override
    public boolean existsByUsername(String username) {
        log.debug("Verificando existencia por username={}", username);
        try {
            return userRepository.existsByUsername(username);
        } catch (DataAccessException e) {
            log.error("Erro ao verificar existencia por username={}: {}", username, e.getMessage(), e);
            throw new UserBusinessException(UserErrorCode.USER_UPDATE_FAILED, "Erro ao verificar existência de usuário por username", username, e);
        }
    }
}
