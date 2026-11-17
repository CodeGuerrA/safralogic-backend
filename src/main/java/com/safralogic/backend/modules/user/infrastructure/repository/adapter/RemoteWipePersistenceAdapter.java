package com.safralogic.backend.modules.user.infrastructure.repository.adapter;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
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
    private final JdbcTemplate jdbc;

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

    /**
     * Leitura sem transação e sem EntityManager: com o OSIV (hoje desligado) a conexão ficaria presa até o fim da
     * requisição, e o refresh chama o Keycloak (até o read timeout de keycloak.http) logo depois. Com JdbcTemplate a
     * conexão volta ao pool assim que a consulta acaba, ligado ou desligado.
     */
    @Override
    public Optional<Instant> latestRequest(String keycloakId) {
        try {
            return jdbc.query(
                    "select requested_at from user_remote_wipe_requests where user_keycloak_id = ?",
                    (rs, row) -> rs.getObject("requested_at", OffsetDateTime.class).toInstant(),
                    keycloakId).stream().findFirst();
        } catch (DataAccessException e) {
            log.error("Erro ao ler pedido de limpeza remota: erro={}", e.getClass().getSimpleName());
            throw new UserBusinessException(UserErrorCode.USER_READ_FAILED,
                    "Erro ao ler pedido de limpeza remota", keycloakId, e);
        }
    }
}
