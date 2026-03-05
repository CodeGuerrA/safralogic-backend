package com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity;

import java.time.LocalDateTime;

import jakarta.persistence.*;

import org.hibernate.annotations.SQLRestriction;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

import lombok.*;

/**
 * Entidade JPA que representa um item na Biblioteca Agrícola.
 * Mapeia a tabela 'agricultural_library' e gerencia o ciclo de vida dos dados
 * históricos e técnicos.
 * Segue o padrão de Soft Delete via @SQLRestriction.
 */
@Entity
@Table(name = "agricultural_library")
@SQLRestriction("active = true")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgriculturalLibraryJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(nullable = false, name = "name")
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, name = "type", length = 30)
    private AgriculturalLibraryType type;

    @Column(nullable = false, name = "user_id")
    private Long userId;

    @Builder.Default
    @Column(nullable = false, name = "active")
    private boolean active = true;

    @Column(name = "created_at", updatable = false)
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
