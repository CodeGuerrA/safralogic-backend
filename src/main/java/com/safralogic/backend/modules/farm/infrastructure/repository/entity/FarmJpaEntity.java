package com.safralogic.backend.modules.farm.infrastructure.repository.entity;

import java.time.LocalDateTime;

import jakarta.persistence.*;

import org.hibernate.annotations.SQLRestriction;

import lombok.*;

/**
 * ENTIDADE JPA: Representa a tabela 'farms' no banco de dados.
 * Utilizada exclusivamente na camada de infraestrutura.
 *
 * SOFT DELETE:
 * O campo 'active' é o mecanismo de soft delete da fazenda.
 * @SQLRestriction("active = true") garante que apenas fazendas ativas sejam
 * retornadas automaticamente em todas as queries JPA.
 *
 * ISOLAMENTO MODULAR:
 * O relacionamento com Producer é armazenado apenas como Long (producer_id),
 * sem @ManyToOne, respeitando os limites do Bounded Context (Modular Monolith).
 * A validação de producer ativo é feita na camada de Application (Services).
 */
@Entity
@Table(name = "farms")
@SQLRestriction("active = true")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FarmJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(nullable = false, name = "name")
    private String name;

    @Column(nullable = false, name = "city")
    private String city;

    @Column(nullable = false, length = 2, name = "state")
    private String state;

    // FK lógica para o módulo Producer — sem @ManyToOne para respeitar os
    // limites do Bounded Context no Modular Monolith.
    @Column(nullable = false, name = "producer_id")
    private Long producerId;

    // Flag de soft delete. true=ativa, false=desativada (invisível nas queries).
    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;

    // updatable=false: o createdAt é definido uma vez no @PrePersist e nunca mais
    // alterado.
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Preenchido automaticamente pelo JPA antes do primeiro INSERT.
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    // Preenchido automaticamente pelo JPA antes de cada UPDATE.
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
