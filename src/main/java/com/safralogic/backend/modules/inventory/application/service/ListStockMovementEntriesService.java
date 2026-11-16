package com.safralogic.backend.modules.inventory.application.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.inventory.application.facade.StockMovementEntry;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.modules.operation.application.facade.OperationSummaryLookup;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationSummary;

import lombok.RequiredArgsConstructor;

/**
 * O extrato do insumo com a operação de cada saída ("Adubação de 16/11/2026, Talhão 01"): a página do
 * {@link ListStockMovementsService} mais uma consulta de lote para as operações dela, só as do usuário.
 * Operação excluída ou de outro usuário fica sem resumo; o id do lançamento continua lá.
 */
@Service
@RequiredArgsConstructor
public class ListStockMovementEntriesService {

    private final ListStockMovementsService movementsService;
    private final OperationSummaryLookup operationLookup;

    public Page<StockMovementEntry> execute(Long itemId, String userId, Pageable pageable) {
        Page<StockMovement> page = movementsService.execute(itemId, userId, pageable);
        List<Long> operationIds = page.getContent().stream().map(StockMovement::getOperationId)
                .filter(Objects::nonNull).distinct().toList();
        Map<Long, OperationSummary> byId = operationIds.isEmpty() ? Map.of()
                : operationLookup.summariesByIds(operationIds, userId).stream()
                        .collect(Collectors.toMap(OperationSummary::id, Function.identity()));
        return page.map(movement -> new StockMovementEntry(movement,
                movement.getOperationId() == null ? null : byId.get(movement.getOperationId())));
    }
}
