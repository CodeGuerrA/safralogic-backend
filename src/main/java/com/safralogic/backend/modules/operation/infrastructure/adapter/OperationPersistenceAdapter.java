package com.safralogic.backend.modules.operation.infrastructure.adapter;

import java.util.List;
import java.util.Optional;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.operation.application.exception.DuplicateClientRequestException;
import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.port.OperationSavePort;
import com.safralogic.backend.modules.operation.domain.port.OperationRestorePort;
import com.safralogic.backend.modules.operation.domain.port.OperationUpdatePort;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE ESCRITA: Responsável por persistir e atualizar operações no banco.
 * Isola o domínio de detalhes JPA — o domínio nunca conhece JPA diretamente.
 *
 * Implementa:
 * - OperationSavePort: salva uma operação (nova ou atualizada); suporta batch
 * via saveAll
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OperationPersistenceAdapter implements OperationSavePort, OperationUpdatePort, OperationRestorePort {

    private static final String CLIENT_REQUEST_CONSTRAINT = "uk_operations_created_by_client_request";

    private final OperationRepository repository;
    private final OperationPersistenceMapper mapper;

    @Override
    @Transactional
    public Operation save(Operation operation) {
        log.debug("Persistindo operacao no banco: fieldId={}", operation.getFieldId());
        try {
            OperationJpaEntity entity = mapper.toJpaEntity(operation);
            OperationJpaEntity saved = repository.save(entity);
            return mapper.toDomain(saved);
        } catch (DataAccessException e) {
            if (violatesClientRequestConstraint(e)) {
                log.info("Envio repetido barrado pela constraint: createdBy={}", operation.getCreatedBy());
                throw new DuplicateClientRequestException(e);
            }
            log.error("Erro ao salvar operacao no banco: erro={}", e.getMessage(), e);
            throw new OperationBusinessException(
                    OperationErrorCode.OPERATION_CREATION_FAILED,
                    "Erro ao salvar operacao",
                    operation.getId(),
                    e);
        }
    }

    private static boolean violatesClientRequestConstraint(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException cve && cve.getConstraintName() != null
                    && cve.getConstraintName().toLowerCase().contains(CLIENT_REQUEST_CONSTRAINT)) {
                return true;
            }
        }
        return false;
    }

    @Override
    @Transactional
    public Optional<Operation> restore(Long id, String userId) {
        if (repository.countRestorable(id, userId) == 0) {
            return Optional.empty();
        }
        repository.reactivate(id);
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    @Transactional
    public Operation update(Operation operation) {
        log.debug("Atualizando operacao no banco: id={}, fieldId={}", operation.getId(), operation.getFieldId());
        try {
            OperationJpaEntity entity = mapper.toJpaEntity(operation);
            OperationJpaEntity saved = repository.save(entity);
            return mapper.toDomain(saved);
        } catch (DataAccessException e) {
            log.error("Erro ao atualizar operacao no banco: id={}, erro={}", operation.getId(), e.getMessage(), e);
            throw new OperationBusinessException(
                    OperationErrorCode.OPERATION_UPDATE_FAILED,
                    "Erro ao atualizar operacao",
                    operation.getId(),
                    e);
        }
    }

    @Override
    @Transactional
    public List<Operation> saveAll(List<Operation> operations) {
        log.debug("Salvando {} operacoes no banco em batch", operations.size());
        try {
            List<OperationJpaEntity> entities = operations.stream()
                    .map(mapper::toJpaEntity)
                    .toList();
            return repository.saveAll(entities).stream()
                    .map(mapper::toDomain)
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro ao salvar operacoes em batch no banco: erro={}", e.getMessage(), e);
            throw new OperationBusinessException(
                    OperationErrorCode.OPERATION_DEACTIVATION_FAILED,
                    "Erro ao salvar operacoes em batch",
                    null,
                    e);
        }
    }
}
