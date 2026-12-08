package com.safralogic.backend.modules.user.domain.enums;

/**
 * Roles disponíveis no sistema.
 *
 * AGRONOMO: quem usa o sistema no dia a dia. Não gerencia usuários.
 * DEV:      acesso total, inclusive criar, desativar e reativar usuários e atribuir ou remover roles
 *           (as rotas do UserController que fazem isso exigem {@code hasRole('DEV')}).
 */
public enum UserRole {
    AGRONOMO,
    DEV
}
