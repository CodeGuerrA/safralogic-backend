package com.safralogic.backend.modules.operation.infrastructure.adapter;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.operation.application.exception.OperationPersistenceException;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationDeletePort;
import com.safralogic.backend.modules.operation.domain.port.OperationSavePort;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE ESCRITA: Responsável por persistir e atualizar operações no banco.
 * Isola o domínio de detalhes JPA — o domínio nunca conhece JPA diretamente.
 *
 * <p>
 * Implementa:
 * <ul>
 * <li>{@code OperationSavePort}: salva uma operação (nova ou atualizada);
 * suporta batch via saveAll</li>
 * <li>{@code OperationDeletePort}: remove uma operação</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Transactional
public class OperationPersistenceAdapter implements OperationSavePort, OperationDeletePort {

    private final OperationRepository repository;
    private final OperationPersistenceMapper mapper;

    @Override
    public Operation save(Operation operation) {
        log.debug("context=saveOperation, fieldId={}", operation.getFieldId());
        try {
            // Converte domínio para JPA (dispara o método default do mapper para vincular o
            // fieldId)
            OperationJpaEntity entity = mapper.toJpaEntity(operation);
            OperationJpaEntity saved = repository.save(entity);
            return mapper.toDomain(saved);
        } catch (DataAccessException e) {
            log.error("context=saveOperation, error={}", e.getMessage(), e);
            throw new OperationPersistenceException("Erro ao salvar operacao", operation.getId(), e);
        }
    }

    /**
     * Persiste uma lista de operações em batch (saveAll do JpaRepository).
     * Evita N queries individuais na cascata de soft delete de talhões.
     */
    @Override
    public List<Operation> saveAll(List<Operation> operations) {
        log.debug("context=saveAllOperations, count={}", operations.size());
        try {
            List<OperationJpaEntity> entities = operations.stream()
                    .map(mapper::toJpaEntity)
                    .collect(Collectors.toList());
            return repository.saveAll(entities).stream()
                    .map(mapper::toDomain)
                    .collect(Collectors.toList());
        } catch (DataAccessException e) {
            log.error("context=saveAllOperations, error={}", e.getMessage(), e);
            throw new OperationPersistenceException("Erro ao salvar operacoes em batch", null, e);
        }
    }

    @Override
    public void deleteById(Long id) {
        log.debug("context=deleteOperationById, id={}", id);
        try {
            repository.deleteById(id);
        } catch (DataAccessException e) {
            log.error("context=deleteOperationById, id={}, error={}", id, e.getMessage(), e);
            throw new OperationPersistenceException("Erro ao deletar operacao", id, e);
        }
    }
}
