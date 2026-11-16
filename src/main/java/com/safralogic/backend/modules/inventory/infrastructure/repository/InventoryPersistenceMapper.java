package com.safralogic.backend.modules.inventory.infrastructure.repository;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.OperationInput;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.modules.inventory.infrastructure.repository.entity.InventoryItemJpaEntity;
import com.safralogic.backend.modules.inventory.infrastructure.repository.entity.OperationInputJpaEntity;
import com.safralogic.backend.modules.inventory.infrastructure.repository.entity.StockMovementJpaEntity;

/** Converte entre o domínio do estoque e as entidades JPA. */
@Component
public class InventoryPersistenceMapper {

    public InventoryItem toDomain(InventoryItemJpaEntity entity) {
        return InventoryItem.builder().id(entity.getId()).farmId(entity.getFarmId()).userId(entity.getUserId())
                .name(entity.getName()).category(entity.getCategory()).unit(entity.getUnit())
                .minimumBalance(entity.getMinimumBalance()).balance(entity.getBalance())
                .averageCost(entity.getAverageCost()).active(entity.isActive())
                .deactivatedAt(entity.getDeactivatedAt()).createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt()).build();
    }

    public InventoryItemJpaEntity toEntity(InventoryItem item) {
        return InventoryItemJpaEntity.builder().id(item.getId()).farmId(item.getFarmId()).userId(item.getUserId())
                .name(item.getName()).category(item.getCategory()).unit(item.getUnit())
                .minimumBalance(item.getMinimumBalance()).balance(item.getBalance())
                .averageCost(item.getAverageCost()).active(item.isActive())
                .deactivatedAt(item.getDeactivatedAt()).createdAt(item.getCreatedAt())
                .updatedAt(item.getUpdatedAt()).build();
    }

    public StockMovement toDomain(StockMovementJpaEntity entity) {
        return StockMovement.builder().id(entity.getId()).itemId(entity.getItemId()).type(entity.getType())
                .quantity(entity.getQuantity()).unitCost(entity.getUnitCost()).totalCost(entity.getTotalCost())
                .occurredOn(entity.getOccurredOn()).operationId(entity.getOperationId())
                .cycleId(entity.getCycleId()).reversesMovementId(entity.getReversesMovementId())
                .note(entity.getNote()).createdBy(entity.getCreatedBy()).createdAt(entity.getCreatedAt()).build();
    }

    public StockMovementJpaEntity toEntity(StockMovement movement) {
        return StockMovementJpaEntity.builder().id(movement.getId()).itemId(movement.getItemId())
                .type(movement.getType()).quantity(movement.getQuantity()).unitCost(movement.getUnitCost())
                .totalCost(movement.getTotalCost()).occurredOn(movement.getOccurredOn())
                .operationId(movement.getOperationId()).cycleId(movement.getCycleId())
                .reversesMovementId(movement.getReversesMovementId()).note(movement.getNote())
                .createdBy(movement.getCreatedBy()).build();
    }

    public OperationInput toDomain(OperationInputJpaEntity entity) {
        return OperationInput.builder().id(entity.getId()).operationId(entity.getOperationId())
                .itemId(entity.getItemId()).quantity(entity.getQuantity())
                .outputMovementId(entity.getOutputMovementId()).build();
    }

    public OperationInputJpaEntity toEntity(OperationInput input) {
        return OperationInputJpaEntity.builder().id(input.getId()).operationId(input.getOperationId())
                .itemId(input.getItemId()).quantity(input.getQuantity())
                .outputMovementId(input.getOutputMovementId()).build();
    }
}
