package com.safralogic.backend.modules.user.domain.enums;

/**
 * Roles disponíveis no sistema.
 *
 * AGRONOMO: acesso administrativo — pode gerenciar usuários e recursos do sistema.
 * DEV:      acesso total irrestrito — role de desenvolvimento, pode fazer tudo.
 */
public enum UserRole {
    AGRONOMO,
    DEV
}
