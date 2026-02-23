package com.safralogic.backend.modules.user.infrastructure.repository.adapter;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.user.application.exception.UserDeleteException;
import com.safralogic.backend.modules.user.application.exception.UserPersistenceException;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.persistence.UserDeletePort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserSavePort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserUpdateEmailPort;
import com.safralogic.backend.modules.user.infrastructure.repository.UserRepository;
import com.safralogic.backend.modules.user.infrastructure.repository.entity.UserJpaEntity;
import com.safralogic.backend.modules.user.infrastructure.repository.mapper.UserPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class UserPersistenceAdapter implements UserSavePort, UserUpdateEmailPort, UserDeletePort {

    private final UserRepository userRepository;
    private final UserPersistenceMapper mapper;

    @Override
    public User save(User user) {
        log.debug("Salvando usuario no banco: keycloakId={}", user.getKeycloakId());
        try {
            UserJpaEntity entity = mapper.toJpaEntity(user);
            UserJpaEntity savedEntity = userRepository.save(entity);
            log.info("Usuario salvo no banco com sucesso: keycloakId={}", user.getKeycloakId());
            return mapper.toDomain(savedEntity);
        } catch (DataAccessException e) {
            log.error("Erro ao salvar usuario no banco: keycloakId={}, erro={}", user.getKeycloakId(), e.getMessage(), e);
            throw new UserPersistenceException("Erro ao salvar usuário", user.getEmail(), e);
        }
    }

    @Override
    public void updateEmail(String id, String email) {
        log.debug("Atualizando email no banco: id={}", id);
        try {
            userRepository.updateEmail(id, email);
            log.info("Email atualizado no banco com sucesso: id={}", id);
        } catch (DataAccessException e) {
            log.error("Erro ao atualizar email no banco: id={}, erro={}", id, e.getMessage(), e);
            throw new UserPersistenceException("Erro ao atualizar email do usuário", null, e);
        }
    }

    @Override
    public void deleteByEmail(String email) {
        log.debug("Deletando usuario por email no banco");
        try {
            userRepository.deleteByEmail(email);
            log.info("Usuario deletado por email no banco com sucesso");
        } catch (DataAccessException e) {
            log.error("Erro ao deletar usuario por email no banco: erro={}", e.getMessage(), e);
            throw new UserDeleteException(
                    "Erro ao deletar usuário por email",
                    email,
                    e);
        }
    }

    @Override
    @Transactional
    public void deleteByKeycloakId(String keycloakId) {
        log.debug("Deletando usuario por keycloakId no banco: keycloakId={}", keycloakId);
        try {
            userRepository.deleteById(keycloakId);
            log.info("Usuario deletado por keycloakId no banco com sucesso: keycloakId={}", keycloakId);
        } catch (DataAccessException e) {
            log.error("Erro ao deletar usuario por keycloakId no banco: keycloakId={}, erro={}", keycloakId, e.getMessage(), e);
            throw new UserPersistenceException(UserErrorCode.USER_DELETION_FAILED, "Erro ao deletar usuário por ID",
                    keycloakId, e);
        }
    }
}
