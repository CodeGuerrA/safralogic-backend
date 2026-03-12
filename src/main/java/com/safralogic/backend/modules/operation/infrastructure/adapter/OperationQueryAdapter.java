package com.safralogic.backend.modules.operation.infrastructure.adapter;

import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.operation.application.exception.OperationPersistenceException;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationFindPort;
import com.safralogic.backend.modules.operation.domain.port.OperationListPort;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE LEITURA: Responsável por consultar operações no banco.
 * Utiliza o param readOnly = true para otimizar transações no banco.
 *
 * Implementa:
 * - OperationFindPort: consulta uma operação específica
 * - OperationListPort: lista operações paginadas de um talhão
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OperationQueryAdapter implements OperationFindPort, OperationListPort {

    private final OperationRepository repository;
    private final OperationPersistenceMapper mapper;

    @Override
    public Optional<Operation> findById(Long id) {
        log.debug("context=findOperationById, id={}", id);
        try {
            return repository.findById(id).map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("context=findOperationById, id={}, error={}", id, e.getMessage(), e);
            throw new OperationPersistenceException("Erro ao buscar operacao", id, e);
        }
    }

    @Override
    public List<Operation> findByFieldId(Long fieldId) {
        log.debug("context=findOperationByFieldId, fieldId={}", fieldId);
        try {
            return repository.findByFieldId(fieldId).stream()
                    .map(mapper::toDomain)
                    .toList();
        } catch (DataAccessException e) {
            log.error("context=findOperationByFieldId, fieldId={}, error={}", fieldId, e.getMessage(), e);
            throw new OperationPersistenceException("Erro ao buscar operacoes por fieldId", fieldId, e);
        }
    }

    @Override
    public Page<Operation> listByFieldId(Long fieldId, Pageable pageable) {
        log.debug("context=listOperationsByField, fieldId={}, page={}", fieldId, pageable.getPageNumber());
        try {
            return repository.findByFieldId(fieldId, pageable).map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("context=listOperationsByField, fieldId={}, error={}", fieldId, e.getMessage(), e);
            throw new OperationPersistenceException("Erro ao listar operacoes do talhao", null, e);
        }
    }

    @Override
    public Page<Operation> listByUserId(String userId, Pageable pageable) {
        log.debug("context=listOperationsByUser, userId={}, page={}", userId, pageable.getPageNumber());
        try {
            return repository.findAllByUserId(userId, pageable).map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("context=listOperationsByUser, userId={}, error={}", userId, e.getMessage(), e);
            throw new OperationPersistenceException("Erro ao listar operacoes do produtor", null, e);
        }
    }
}
