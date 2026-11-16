package com.safralogic.backend.modules.inventory.infrastructure.repository.adapter;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.inventory.application.exception.InventoryBusinessException;
import com.safralogic.backend.modules.inventory.domain.dto.CycleInputCost;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryErrorCode;
import com.safralogic.backend.modules.inventory.domain.enums.MovementType;
import com.safralogic.backend.modules.inventory.domain.port.InputCostPort;
import com.safralogic.backend.modules.inventory.domain.port.StockMovementPort;
import com.safralogic.backend.modules.inventory.infrastructure.repository.InventoryPersistenceMapper;
import com.safralogic.backend.modules.inventory.infrastructure.repository.StockMovementRepository;
import com.safralogic.backend.modules.inventory.infrastructure.repository.entity.StockMovementJpaEntity;
import com.safralogic.backend.modules.operation.domain.port.StockCostCoveragePort;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;
import com.safralogic.backend.shared.pagination.SpringPages;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Extrato e custo por safra: um adapter, três portas (o extrato do insumo, a soma de custo da safra e a tomada da
 * operação que pergunta quais operações já têm custo pela baixa, respondida pela mesma regra de
 * {@link #operationIdsWithCost}).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StockMovementAdapter implements StockMovementPort, InputCostPort, StockCostCoveragePort {

    private static final List<MovementType> COST_TYPES = List.of(MovementType.OUTPUT, MovementType.REVERSAL);

    private final StockMovementRepository repository;
    private final InventoryPersistenceMapper mapper;

    @Override
    @Transactional
    public StockMovement save(StockMovement movement) {
        try {
            return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(movement)));
        } catch (DataAccessException e) {
            log.error("Falha ao gravar lançamento: {}", e.getMessage(), e);
            throw new InventoryBusinessException(InventoryErrorCode.INVENTORY_PERSISTENCE_FAILED,
                    "Falha ao gravar o lançamento do estoque", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<StockMovement> findById(Long id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<StockMovement> listByItemId(Long itemId, PageQuery pageQuery) {
        Page<StockMovementJpaEntity> page = repository.findByItemId(itemId, SpringPages.toPageable(pageQuery));
        return new PageResult<>(page.getContent().stream().map(mapper::toDomain).toList(), page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CycleInputCost> summarizeByCycle(Collection<Long> cycleIds) {
        if (cycleIds == null || cycleIds.isEmpty()) {
            return List.of();
        }
        return repository.summarizeCostByCycle(cycleIds, COST_TYPES);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> operationIdsWithCost(Collection<Long> cycleIds) {
        if (cycleIds == null || cycleIds.isEmpty()) {
            return List.of();
        }
        return repository.findOperationIdsWithCost(cycleIds, COST_TYPES);
    }

    @Override
    @Transactional(readOnly = true)
    public Set<Long> operationIdsWithStockCost(Long cycleId) {
        return Set.copyOf(operationIdsWithCost(List.of(cycleId)));
    }
}
