package com.safralogic.backend.modules.producer.application.event;

/**
 * Evento disparado quando um produtor é inativado (soft delete).
 * Serve para que outros módulos (como Farm) possam realizar operações em cascata
 * sem criar dependência direta (acoplamento) com o módulo Producer.
 *
 * @param producerId ID do produtor desativado
 * @param userId     ID do usuário que solicitou a desativação
 */
public record ProducerDeletedEvent(Long producerId, String userId) {
}
