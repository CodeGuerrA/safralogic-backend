package com.safralogic.backend.modules.user.infrastructure.repository.adapter;

import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;
import com.safralogic.backend.modules.user.infrastructure.repository.UserRepository;
import com.safralogic.backend.modules.user.infrastructure.repository.mapper.UserPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE LEITURA: Responsável por consultar usuários no banco de dados.
 * Isola o domínio de detalhes JPA — o domínio nunca conhece JPA diretamente.
 *
 * Implementa:
 * - UserFindPort: busca por keycloakId, email, username e listagem geral
 *
 * SEGURANÇA: Todas as queries são gerenciadas pelo JPA/Hibernate via
 * PreparedStatements.
 * Nenhum valor é concatenado diretamente em SQL.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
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
            throw new UserBusinessException(UserErrorCode.USER_READ_FAILED, "Erro ao buscar usuário por Keycloak ID", keycloakId, e);
        }
    }

    @Override
    public Optional<User> findByIdIncludingInactive(String keycloakId) {
        log.debug("Buscando usuario (incluindo inativos) por keycloakId={}", keycloakId);
        try {
            return userRepository.findByIdIncludingInactive(keycloakId).map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar usuario (incluindo inativos) por keycloakId={}: {}", keycloakId, e.getMessage(), e);
            throw new UserBusinessException(UserErrorCode.USER_READ_FAILED, "Erro ao buscar usuário por Keycloak ID incluindo inativos", keycloakId, e);
        }
    }

    @Override
    public Optional<User> findByEmail(String email) {
        log.debug("Buscando usuario por email");
        try {
            return userRepository.findFirstByEmailIgnoreCaseOrderByCreatedAtAsc(email.trim()).map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar usuario por email: {}", e.getMessage(), e);
            throw new UserBusinessException(UserErrorCode.USER_READ_FAILED, "Erro ao buscar usuário por email", email, e);
        }
    }

    @Override
    public List<User> findAll() {
        log.debug("Buscando todos os usuarios");
        try {
            return userRepository.findAll().stream()
                    .map(mapper::toDomain)
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro ao buscar todos os usuarios: {}", e.getMessage(), e);
            throw new UserBusinessException(UserErrorCode.USER_READ_FAILED, "Erro ao buscar todos os usuários", null, e);
        }
    }

    @Override
    public List<String> findUsernamesByBaseUsername(String baseUsername) {
        log.debug("Buscando usernames por baseUsername={}", baseUsername);
        try {
            return userRepository.findUsernamesByBaseUsernameIncludingInactive(baseUsername);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar usernames por baseUsername={}: {}", baseUsername, e.getMessage(), e);
            throw new UserBusinessException(UserErrorCode.USER_READ_FAILED, "Erro ao buscar usernames", null, e);
        }
    }

    @Override
    public String findIdByLogin(String login) {
        // PII: login só em debug, conforme Pilar 8
        log.debug("Buscando id do usuario por login={}", login);
        try {
            return userRepository.findIdByLogin(login.trim());
        } catch (DataAccessException e) {
            log.error("Erro ao buscar id do usuario por login: {}", e.getMessage(), e);
            throw new UserBusinessException(UserErrorCode.USER_READ_FAILED, "Erro ao buscar id do usuário", login, e);
        }
    }
}
