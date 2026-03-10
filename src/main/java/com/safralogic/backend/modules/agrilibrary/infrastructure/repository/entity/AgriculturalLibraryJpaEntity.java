package com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity;

import java.time.LocalDateTime;

import jakarta.persistence.*;

import org.hibernate.annotations.SQLRestriction;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Entidade JPA que representa um item na Biblioteca Agrícola.
 * Mapeia a tabela 'agricultural_library' e gerencia o ciclo de vida dos dados
 * históricos e técnicos.
 * Segue o padrão de Soft Delete via @SQLRestriction.
 *
 * ÍNDICES:
 * user_id não é uma FK JPA formal (é um Long simples que referencia o usuário),
 * portanto o Hibernate não cria índice automático nela. Sem o índice, as
 * queries
 * AgriculturalLibraryRepository.findByIdAndUserId e search() — que filtram por
 * userId em todo resultado — fariam Sequential Scan completo da tabela.
 * O índice abaixo garante que o banco localize os itens do usuário em O(log n).
 */
@Entity
@Table(name = "agricultural_library", indexes = {
        @Index(name = "idx_agricultural_library_user_id_active", columnList = "user_id, active")
})
@SQLRestriction("active = true")
@Getter
@Setter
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
    private String userId;

    @Column(nullable = false, name = "active")
    private boolean active = true;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "deactivated_at")
    private LocalDateTime deactivatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
