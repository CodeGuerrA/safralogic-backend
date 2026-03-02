package com.safralogic.backend.modules.user.domain.dto;

/**
 * DOMAIN DTO: Representa os dados necessários para criar um usuário.
 * Java puro — zero dependências de frameworks.
 */
public record CreateUserDomainRequest(
        String email,
        String firstName,
        String lastName) {
}
