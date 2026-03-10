package com.safralogic.backend.modules.farm.application.event;

/**
 * Evento publicado quando uma fazenda é inativada (soft delete).
 * Permite que o módulo de Talhão reaja sem acoplamento direto ao módulo Farm.
 *
 * @param farmId ID da fazenda desativada
 * @param userId ID do usuário que originou a ação
 */
public record FarmDeletedEvent(Long farmId, String userId) {
}
