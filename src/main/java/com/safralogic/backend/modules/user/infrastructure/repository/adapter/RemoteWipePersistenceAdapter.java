package com.safralogic.backend.modules.user.infrastructure.repository.adapter;

import java.time.Instant;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.persistence.RemoteWipePort;
import com.safralogic.backend.modules.user.infrastructure.repository.RemoteWipeRequestRepository;
import com.safralogic.backend.modules.user.infrastructure.repository.entity.RemoteWipeRequestJpaEntity;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class RemoteWipePersistenceAdapter implements RemoteWipePort {

    private final RemoteWipeRequestRepository repository;

    @Override
    @Transactional
    public void request(String keycloakId, Instant requestedAt) {
        try {
            repository.saveAndFlush(new RemoteWipeRequestJpaEntity(keycloakId, requestedAt));
        } catch (DataAccessException e) {
            log.error("Erro ao gravar pedido de limpeza remota: erro={}", e.getClass().getSimpleName());
            throw new UserBusinessException(UserErrorCode.USER_UPDATE_FAILED,
                    "Erro ao gravar pedido de limpeza remota", keycloakId, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Instant> latestRequest(String keycloakId) {
        try {
            return repository.findById(keycloakId).map(RemoteWipeRequestJpaEntity::getRequestedAt);
        } catch (DataAccessException e) {
            log.error("Erro ao ler pedido de limpeza remota: erro={}", e.getClass().getSimpleName());
            throw new UserBusinessException(UserErrorCode.USER_READ_FAILED,
                    "Erro ao ler pedido de limpeza remota", keycloakId, e);
        }
    }
}
