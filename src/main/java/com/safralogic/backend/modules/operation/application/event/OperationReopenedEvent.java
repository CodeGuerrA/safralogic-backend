package com.safralogic.backend.modules.operation.application.event;

/** Publicado quando uma operação finalizada é reaberta, na mesma transação, para desfazer o que a finalização gerou. */
public record OperationReopenedEvent(Long operationId, String userId) {
}
