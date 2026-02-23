package com.safralogic.backend.modules.user.domain.entity;

import java.time.LocalDateTime;

import lombok.*;

/**
 * Entidade de domínio representando um usuário.
 * Esta classe é um POJO puro, sem dependências de frameworks.
 * Campos são imutáveis após criação — mutações ocorrem via métodos de negócio.
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    private String username;
    private String email;
    private String keycloakId;
    private String firstName;
    private String lastName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * Vincula este usuário ao provedor de identidade externo.
     * Chamado após a criação bem-sucedida no Identity Provider.
     *
     * @param keycloakId ID retornado pelo provedor de identidade
     */
    public void assignKeycloakId(String keycloakId) {
        if (keycloakId == null || keycloakId.isBlank()) {
            throw new IllegalArgumentException("keycloakId não pode ser nulo ou vazio");
        }
        this.keycloakId = keycloakId;
    }
}
