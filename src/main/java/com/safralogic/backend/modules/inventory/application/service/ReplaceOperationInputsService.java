package com.safralogic.backend.modules.inventory.application.service;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.inventory.application.exception.InventoryBusinessException;
import com.safralogic.backend.modules.inventory.domain.dto.OperationInputLine;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.OperationInput;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryErrorCode;
import com.safralogic.backend.modules.inventory.domain.port.OperationInputPort;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Troca a lista de insumos de uma operação ainda pendente. Planejar não baixa nada: a baixa vem ao finalizar.
 * A operação é lida com a linha travada, então uma finalização em curso termina antes e a troca, que chegou
 * tarde, é recusada. Operação finalizada não muda de insumo: reabrir é o caminho.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReplaceOperationInputsService {

    private final InventoryAccessGuard accessGuard;
    private final FindInventoryItemService findItemService;
    private final OperationInputPort inputPort;
    private final ListOperationInputsService listService;

    public record Line(Long itemId, BigDecimal quantity) {
    }

    @Transactional
    public List<OperationInputLine> execute(Long operationId, List<Line> lines, String userId) {
        InventoryAccessGuard.OwnedOperation owned = accessGuard.requireOwnedOperationForUpdate(operationId, userId);
        if (owned.operation().getStatus() == OperationStatus.COMPLETED) {
            throw new InventoryBusinessException(InventoryErrorCode.INVENTORY_OPERATION_COMPLETED,
                    "Operação finalizada não troca de insumo: reabra antes. operationId=" + operationId);
        }
        Set<Long> seen = new HashSet<>();
        for (Line line : lines) {
            if (line.quantity() == null || line.quantity().signum() <= 0) {
                throw new InventoryBusinessException(InventoryErrorCode.INVENTORY_INVALID_QUANTITY,
                        "A quantidade deve ser maior que zero");
            }
            if (!seen.add(line.itemId())) {
                throw new InventoryBusinessException(InventoryErrorCode.INVENTORY_DUPLICATE_INPUT,
                        "Insumo repetido na operação: itemId=" + line.itemId());
            }
            // O insumo é do depósito da fazenda da operação; o de outra fazenda é "não encontrado".
            InventoryItem item = findItemService.execute(line.itemId(), userId);
            if (!item.getFarmId().equals(owned.farmId())) {
                throw new InventoryBusinessException(InventoryErrorCode.INVENTORY_ITEM_NOT_FOUND,
                        "Insumo não encontrado na fazenda da operação: id=" + line.itemId());
            }
        }
        inputPort.deleteByOperationId(operationId);
        for (Line line : lines) {
            inputPort.save(OperationInput.builder().operationId(operationId).itemId(line.itemId())
                    .quantity(line.quantity()).build());
        }
        log.info("Insumos da operação trocados: operationId={}, linhas={}", operationId, lines.size());
        return listService.linesOf(operationId, userId);
    }
}
