package com.safralogic.backend.modules.user.infrastructure.repository.adapter;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.persistence.UserSavePort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserUpdateEmailPort;
import com.safralogic.backend.modules.user.infrastructure.repository.UserRepository;
import com.safralogic.backend.modules.user.infrastructure.repository.entity.UserJpaEntity;
import com.safralogic.backend.modules.user.infrastructure.repository.mapper.UserPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
@Transactional
public class UserPersistenceAdapter implements UserSavePort, UserUpdateEmailPort {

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
            // A mensagem do PostgreSQL traz o valor da chave ("Key (user_email)=(...)"): não vai ao log nem à
            // exceção (o handler registra a causa em WARN). A pilha completa fica só em DEBUG.
            log.error("Erro ao salvar usuario no banco: keycloakId={}, causa={}", user.getKeycloakId(),
                    e.getClass().getSimpleName());
            log.debug("Detalhe do erro ao salvar usuario no banco: keycloakId={}", user.getKeycloakId(), e);
            throw new UserBusinessException(UserErrorCode.USER_SAVE_FAILED, "Erro ao salvar usuário", user.getEmail());
        }
    }

    @Override
    public void updateEmail(String id, String email) {
        log.debug("Atualizando email no banco: id={}", id);
        try {
            userRepository.updateEmail(id, email);
            log.info("Email atualizado no banco com sucesso: id={}", id);
        } catch (DataAccessException e) {
            log.error("Erro ao atualizar email no banco: id={}, causa={}", id, e.getClass().getSimpleName());
            log.debug("Detalhe do erro ao atualizar email no banco: id={}", id, e);
            throw new UserBusinessException(UserErrorCode.USER_UPDATE_FAILED, "Erro ao atualizar email do usuário", email);
        }
    }
}

