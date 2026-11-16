package com.safralogic.backend.modules.operation.application.event;

import java.time.LocalDate;

/**
 * Publicado quando uma operação é finalizada, dentro da mesma transação da finalização. Quem escuta (o estoque,
 * para dar baixa nos insumos) roda junto: se recusar, a finalização inteira é desfeita. O módulo de operação
 * não conhece quem escuta.
 *
 * @param date a data em que a operação aconteceu no campo
 */
public record OperationCompletedEvent(Long operationId, Long fieldId, Long cycleId, LocalDate date, String userId) {
}
