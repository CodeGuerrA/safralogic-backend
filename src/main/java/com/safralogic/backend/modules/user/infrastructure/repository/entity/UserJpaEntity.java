package com.safralogic.backend.modules.user.infrastructure.repository.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.time.LocalDateTime;

import jakarta.persistence.*;

import org.hibernate.annotations.SQLRestriction;

import com.safralogic.backend.modules.user.domain.enums.UserRole;

import lombok.*;

/**
 * ENTIDADE JPA: Representa a tabela 'users' no banco de dados.
 * Utilizada exclusivamente na camada de infraestrutura.
 *
 * SOFT DELETE:
 * O campo 'active' é o mecanismo de soft delete. Ao invés de executar um DELETE
 * SQL,
 * atualizamos active=false. O registro permanece no banco para fins de
 * integridade
 * referencial, mas fica invisível para o restante do sistema.
 *
 * @SQLRestriction("active = true") — adiciona automaticamente "AND active =
 * true"
 * em todas as queries geradas pelo JPA/Hibernate para esta entidade,
 * sem precisar filtrar manualmente em cada repositório ou serviço.
 */
@Entity
@Table(schema = "account", name = "users")
@SQLRestriction("active = true")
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

    @Enumerated(EnumType.STRING)
    @Column(name = "user_role")
    private UserRole role;

    // Flag de soft delete. true=ativo, false=desativado (invisível nas queries).
    // @Builder.Default garante que novos registros já nasçam com active=true.
    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;

    // O createdAt é definido uma vez no @PrePersist. A coluna não tem updatable=false: só o código
    // garante que ele não muda.
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "deactivated_at")
    private LocalDateTime deactivatedAt;

    // Preenchido automaticamente pelo JPA antes do primeiro INSERT.
    @PrePersist
    protected void onCreate() {
        createdAt = nowDateTime();
    }

    // Preenchido automaticamente pelo JPA antes de cada UPDATE.
    @PreUpdate
    protected void onUpdate() {
        updatedAt = nowDateTime();
    }
}
