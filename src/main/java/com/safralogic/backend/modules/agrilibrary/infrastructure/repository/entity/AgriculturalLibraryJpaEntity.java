package com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.*;

import org.hibernate.annotations.SQLRestriction;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.shared.sync.ChangeTracked;

import lombok.*;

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
 * userId em cada resultado — fariam Sequential Scan completo da tabela.
 * O índice abaixo garante que o banco localize os itens do usuário em O(log n).
 */
@Entity
// "Nome único por conta entre os ativos" é o índice único parcial uk_agri_library_user_name_active, criado por
// docs/sql/2026-11-agri-library-unique-name.sql: @Index não tem WHERE nem expressão, então ele não aparece aqui.
@Table(schema = "agrilibrary", name = "agricultural_library", indexes = {
        @Index(name = "idx_agricultural_library_user_id_active", columnList = "user_id, active")
}, uniqueConstraints = {
        // NULLs não colidem no Postgres: item sem clientRequestId (web) segue livre.
        @UniqueConstraint(name = "uk_agri_library_user_client_request", columnNames = { "user_id", "client_request_id" })
})
@SQLRestriction("active = true")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(of = "id")
public class AgriculturalLibraryJpaEntity implements ChangeTracked {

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

    // Coluna anulável: com ddl-auto=update entra sem reescrever a tabela; linhas antigas ficam nulas.
    @Column(name = "client_request_id")
    private UUID clientRequestId;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "deactivated_at")
    private LocalDateTime deactivatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = nowDateTime();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = nowDateTime();
    }
}
