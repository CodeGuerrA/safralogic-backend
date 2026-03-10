package com.safralogic.backend.modules.field.application.event;

/**
 * Evento publicado quando um talhão é inativado (soft delete).
 * Permite que o módulo de Operações reaja sem acoplamento direto ao módulo Field.
 *
 * @param fieldId ID do talhão desativado
 * @param userId  ID do usuário que originou a ação
 */
public record FieldDeletedEvent(Long fieldId, String userId) {
}
