package com.safralogic.backend.modules.alert.infrastructure.repository.adapter;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.alert.application.exception.AlertBusinessException;
import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.enums.AlertErrorCode;
import com.safralogic.backend.modules.alert.domain.port.AlertFindPort;
import com.safralogic.backend.modules.alert.domain.port.AlertListPort;
import com.safralogic.backend.modules.alert.domain.port.AlertSavePort;
import com.safralogic.backend.modules.alert.domain.port.AlertUpdatePort;
import com.safralogic.backend.modules.alert.infrastructure.repository.AlertRepository;
import com.safralogic.backend.modules.alert.infrastructure.repository.mapper.AlertPersistenceMapper;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;
import com.safralogic.backend.shared.pagination.SpringPages;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Persistência dos alertas: um adaptador para as quatro portas, que falam todas da mesma tabela. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertPersistenceAdapter implements AlertSavePort, AlertUpdatePort, AlertFindPort, AlertListPort {

    private static final String UNIQUE_KEY = "uk_alerts_user_dedupe_key";
    private static final int IN_BATCH = 1000;

    private final AlertRepository repository;
    private final AlertPersistenceMapper mapper;

    /**
     * Sem {@code @Transactional} de propósito: a violação do índice único tem de estourar dentro da transação
     * do próprio {@code save} do repositório (que então desfaz limpo) e ser tratada aqui fora. Capturar
     * dentro de uma transação aberta deixaria a sessão do Hibernate inutilizável.
     */
    @Override
    public boolean saveIfAbsent(Alert alert) {
        if (repository.existsByUserIdAndDedupeKey(alert.getUserId(), alert.getDedupeKey())) {
            return false;
        }
        try {
            repository.saveAndFlush(mapper.toJpaEntity(alert));
            return true;
        } catch (DataIntegrityViolationException e) {
            if (!isDuplicateKey(e)) {
                // NOT NULL, tamanho de coluna, etc.: erro de verdade, não duplicata.
                throw new AlertBusinessException(AlertErrorCode.ALERT_SAVE_FAILED, "Erro ao gravar alerta", e);
            }
            // Outra instância gravou a mesma chave entre a conferência e a gravação: o fato já está avisado.
            log.info("context=AlertPersistenceAdapter, action=saveIfAbsent, result=duplicate, type={}", alert.getType());
            return false;
        } catch (DataAccessException e) {
            throw new AlertBusinessException(AlertErrorCode.ALERT_SAVE_FAILED, "Erro ao gravar alerta", e);
        }
    }

    /** Violação de unicidade: SQLState 23505 (Postgres e H2) ou a constraint nomeada pela própria tabela. */
    private static boolean isDuplicateKey(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof SQLException sql && "23505".equals(sql.getSQLState())) {
                return true;
            }
            if (t instanceof ConstraintViolationException cve && cve.getConstraintName() != null
                    && cve.getConstraintName().toLowerCase(Locale.ROOT).contains(UNIQUE_KEY)) {
                return true;
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return false;
    }

    @Override
    @Transactional
    public int markRead(Long alertId, String userId, LocalDateTime now) {
        return repository.markRead(alertId, userId, now);
    }

    @Override
    @Transactional
    public int markAllRead(String userId, LocalDateTime now) {
        return repository.markAllRead(userId, now);
    }

    @Override
    @Transactional
    public int resolveAll(Collection<Long> alertIds, LocalDateTime now) {
        // IN em lotes: o Postgres aceita 32 mil parâmetros, mas a lista grande do dia de limpeza não precisa chegar lá.
        int changed = 0;
        List<Long> ids = List.copyOf(alertIds);
        for (int from = 0; from < ids.size(); from += IN_BATCH) {
            changed += repository.resolveAll(ids.subList(from, Math.min(from + IN_BATCH, ids.size())), now);
        }
        return changed;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Alert> findByIdAndUserId(Long id, String userId) {
        try {
            return repository.findByIdAndUserId(id, userId).map(mapper::toDomainEntity);
        } catch (DataAccessException e) {
            throw new AlertBusinessException(AlertErrorCode.ALERT_READ_FAILED, "Erro ao buscar alerta", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<Alert> findOpenByUserId(String userId) {
        return repository.findOpenByUserId(userId).stream().map(mapper::toDomainEntity).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Alert> findOpenAfterId(long afterId, int limit) {
        return repository.findOpenAfterId(afterId, PageRequest.of(0, limit)).stream().map(mapper::toDomainEntity).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Alert> listByUser(String userId, boolean includeResolved, PageQuery pageQuery) {
        try {
            // A ordem vem da consulta (não lidos primeiro); o Pageable carrega só a página e o tamanho.
            return SpringPages.toResult(repository
                    .findPageByUserId(userId, includeResolved,
                            PageRequest.of(pageQuery.page(), pageQuery.size()))
                    .map(mapper::toDomainEntity));
        } catch (DataAccessException e) {
            throw new AlertBusinessException(AlertErrorCode.ALERT_READ_FAILED, "Erro ao listar alertas", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public long countUnread(String userId) {
        try {
            return repository.countUnread(userId);
        } catch (DataAccessException e) {
            throw new AlertBusinessException(AlertErrorCode.ALERT_READ_FAILED, "Erro ao contar alertas", e);
        }
    }
}
