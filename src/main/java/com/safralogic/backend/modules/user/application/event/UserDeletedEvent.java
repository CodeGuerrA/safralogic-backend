package com.safralogic.backend.modules.user.application.event;

/**
 * Evento publicado quando um usuário é inativado (soft delete).
 * Permite que módulos de Produtor e BibliotecaAgrícola reajam
 * sem acoplamento direto ao módulo User.
 *
 * @param userId ID Keycloak do usuário desativado
 */
public record UserDeletedEvent(String userId) {
}
