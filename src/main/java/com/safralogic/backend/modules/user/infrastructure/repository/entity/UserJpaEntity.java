package com.safralogic.backend.modules.user.infrastructure.repository.entity;

import java.time.LocalDateTime;

import jakarta.persistence.*;

import lombok.*;

/**
 * Entidade JPA para persistência de usuários.
 * Esta classe contém as anotações JPA e é utilizada apenas na camada de
 * infraestrutura.
 */
@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserJpaEntity {

    @Id
    @Column(name = "user_keycloak_id", unique = true)
    private String keycloakId;

    @Column(nullable = false, name = "user_name")
    private String username;

    @Column(nullable = false, unique = true, name = "user_email")
    private String email;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
