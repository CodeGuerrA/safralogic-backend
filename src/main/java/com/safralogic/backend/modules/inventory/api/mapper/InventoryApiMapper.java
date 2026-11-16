package com.safralogic.backend.modules.inventory.api.mapper;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.inventory.api.dto.response.InventoryItemResponse;
import com.safralogic.backend.modules.inventory.api.dto.response.MovementOperationResponse;
import com.safralogic.backend.modules.inventory.api.dto.response.OperationInputResponse;
import com.safralogic.backend.modules.inventory.api.dto.response.StockMovementResponse;
import com.safralogic.backend.modules.inventory.application.facade.StockMovementEntry;
import com.safralogic.backend.modules.inventory.domain.dto.OperationInputLine;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationSummary;

@Component
public class InventoryApiMapper {

    public InventoryItemResponse toResponse(InventoryItem item) {
        return new InventoryItemResponse(item.getId(), item.getFarmId(), item.getName(), item.getCategory(),
                item.getUnit(), item.getBalance(), item.getAverageCost(), item.stockValue(),
                item.getMinimumBalance(), item.status());
    }

    public StockMovementResponse toResponse(StockMovement movement) {
        return new StockMovementResponse(movement.getId(), movement.getItemId(), movement.getType(),
                movement.getQuantity(), movement.getUnitCost(), movement.getTotalCost(), movement.getOccurredOn(),
                movement.getOperationId(), movement.getReversesMovementId(), movement.getNote(),
                movement.getCreatedAt(), null);
    }

    public StockMovementResponse toResponse(StockMovementEntry entry) {
        StockMovement movement = entry.movement();
        OperationSummary operation = entry.operation();
        return new StockMovementResponse(movement.getId(), movement.getItemId(), movement.getType(),
                movement.getQuantity(), movement.getUnitCost(), movement.getTotalCost(), movement.getOccurredOn(),
                movement.getOperationId(), movement.getReversesMovementId(), movement.getNote(),
                movement.getCreatedAt(), operation == null ? null : new MovementOperationResponse(operation.id(),
                        operation.type(), operation.date(), operation.fieldId(), operation.fieldName()));
    }

    public OperationInputResponse toResponse(OperationInputLine line) {
        return new OperationInputResponse(line.itemId(), line.itemName(), line.unit(), line.quantity(),
                line.balance(), line.shortage(), line.unitCost(), line.cost(), line.consumed());
    }
}
