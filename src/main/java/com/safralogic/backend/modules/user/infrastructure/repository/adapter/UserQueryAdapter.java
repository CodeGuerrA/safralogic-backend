package com.safralogic.backend.modules.user.infrastructure.repository.adapter;

import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;
import com.safralogic.backend.modules.user.infrastructure.repository.UserRepository;
import com.safralogic.backend.modules.user.infrastructure.repository.mapper.UserPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserQueryAdapter implements UserFindPort {

    private final UserRepository userRepository;
    private final UserPersistenceMapper mapper;

    @Override
    public Optional<User> findByKeycloakId(String keycloakId) {
        log.debug("Buscando usuario por keycloakId={}", keycloakId);
        try {
            return userRepository.findById(keycloakId).map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar usuario por keycloakId={}: {}", keycloakId, e.getMessage(), e);
            throw new UserBusinessException(UserErrorCode.USER_UPDATE_FAILED, "Erro ao buscar usuário por Keycloak ID", keycloakId, e);
        }
    }

    @Override
    public Optional<User> findByIdIncludingInactive(String keycloakId) {
        log.debug("Buscando usuario (incluindo inativos) por keycloakId={}", keycloakId);
        try {
            return userRepository.findByIdIncludingInactive(keycloakId).map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar usuario (incluindo inativos) por keycloakId={}: {}", keycloakId, e.getMessage(),
                    e);
            throw new UserBusinessException(UserErrorCode.USER_UPDATE_FAILED, "Erro ao buscar usuário por Keycloak ID incluindo inativos", keycloakId,
                    e);
        }
    }

    @Override
    public Optional<User> findByEmail(String email) {
        log.debug("Buscando usuario por email");
        try {
            return userRepository.findByEmail(email).map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar usuario por email: {}", e.getMessage(), e);
            throw new UserBusinessException(UserErrorCode.USER_UPDATE_FAILED, "Erro ao buscar usuário por email", email, e);
        }
    }

    @Override
    public List<User> findAll() {
        log.debug("Buscando todos os usuarios");
        try {
            return userRepository.findAll().stream() // 1. Cria o Stream da lista do banco
                    .map(mapper::toDomain) // 2. Transforma cada JpaEntity em User (Domínio)
                    .toList(); // 3. Fecha o stream e gera uma nova List<User>
        } catch (DataAccessException e) {
            log.error("Erro ao buscar todos os usuarios: {}", e.getMessage(), e);
            throw new UserBusinessException(UserErrorCode.USER_UPDATE_FAILED, "Erro ao buscar todos os usuários", null, e);
        }
    }

    @Override
    public List<String> findUsernamesByBaseUsername(String baseUsername) {
        log.debug("Buscando usernames por baseUsername={}", baseUsername);
        try {
            return userRepository.findUsernamesByBaseUsername(baseUsername);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar usernames por baseUsername={}: {}", baseUsername, e.getMessage(), e);
            throw new UserBusinessException(UserErrorCode.USER_UPDATE_FAILED, "Erro ao buscar usernames", null, e);
        }
    }

    @Override
    public String findIdByUsername(String username) {
        log.debug("Buscando id do usuario por username={}", username);
        try {
            return userRepository.findIdByUsername(username);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar id do usuario por username={}: {}", username, e.getMessage(), e);
            throw new UserBusinessException(UserErrorCode.USER_UPDATE_FAILED, "Erro ao buscar id do usuário", username, e);
        }
    }
}
