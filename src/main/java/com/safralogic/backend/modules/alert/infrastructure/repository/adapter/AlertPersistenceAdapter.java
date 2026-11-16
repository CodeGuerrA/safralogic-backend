package com.safralogic.backend.modules.alert.infrastructure.repository.adapter;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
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
            // Outra instância gravou a mesma chave entre a conferência e a gravação: o fato já está avisado.
            log.info("context=AlertPersistenceAdapter, action=saveIfAbsent, result=duplicate, type={}", alert.getType());
            return false;
        } catch (DataAccessException e) {
            throw new AlertBusinessException(AlertErrorCode.ALERT_SAVE_FAILED, "Erro ao gravar alerta", e);
        }
    }

    @Override
    @Transactional
    public Alert update(Alert alert) {
        try {
            return mapper.toDomainEntity(repository.save(mapper.toJpaEntity(alert)));
        } catch (DataAccessException e) {
            throw new AlertBusinessException(AlertErrorCode.ALERT_SAVE_FAILED, "Erro ao atualizar alerta", e);
        }
    }

    @Override
    @Transactional
    public int markAllRead(String userId, LocalDateTime now) {
        return repository.markAllRead(userId, now);
    }

    @Override
    @Transactional
    public int resolveAll(Collection<Long> alertIds, LocalDateTime now) {
        return repository.resolveAll(alertIds, now);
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
    public List<Alert> findAllOpen() {
        return repository.findAllOpen().stream().map(mapper::toDomainEntity).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Alert> listByUser(String userId, boolean includeResolved, PageQuery pageQuery) {
        try {
            // A ordem vem da consulta (não lidos primeiro); o Pageable carrega só a página e o tamanho.
            return SpringPages.toResult(repository
                    .findPageByUserId(userId, includeResolved,
                            org.springframework.data.domain.PageRequest.of(pageQuery.page(), pageQuery.size()))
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
