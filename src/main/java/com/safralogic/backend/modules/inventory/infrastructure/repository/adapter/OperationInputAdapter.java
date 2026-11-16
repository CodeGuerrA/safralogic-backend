package com.safralogic.backend.modules.inventory.infrastructure.repository.adapter;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.inventory.domain.entity.OperationInput;
import com.safralogic.backend.modules.inventory.domain.port.OperationInputPort;
import com.safralogic.backend.modules.inventory.infrastructure.repository.InventoryPersistenceMapper;
import com.safralogic.backend.modules.inventory.infrastructure.repository.OperationInputRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class OperationInputAdapter implements OperationInputPort {

    private final OperationInputRepository repository;
    private final InventoryPersistenceMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public List<OperationInput> findByOperationId(Long operationId) {
        return repository.findByOperationIdOrderByIdAsc(operationId).stream().map(mapper::toDomain).toList();
    }

    @Override
    @Transactional
    public OperationInput save(OperationInput input) {
        return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(input)));
    }

    @Override
    @Transactional
    public void deleteByOperationId(Long operationId) {
        repository.deleteByOperationId(operationId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsUnconsumedByItemId(Long itemId) {
        return repository.existsByItemIdAndOutputMovementIdIsNull(itemId);
    }
}
