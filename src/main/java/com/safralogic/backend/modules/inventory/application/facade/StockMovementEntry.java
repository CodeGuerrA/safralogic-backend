package com.safralogic.backend.modules.inventory.application.facade;

import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationSummary;

/**
 * Um lançamento do extrato e, quando ele veio de uma operação que ainda existe, o resumo dela. Fica ao lado da
 * fachada porque é o que a fachada devolve para a borda (controlador e mapper), sem a borda importar o service.
 */
public record StockMovementEntry(StockMovement movement, OperationSummary operation) {
}
