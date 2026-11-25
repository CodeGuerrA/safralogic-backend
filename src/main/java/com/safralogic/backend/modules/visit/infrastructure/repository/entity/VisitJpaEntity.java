package com.safralogic.backend.modules.visit.infrastructure.repository.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.*;

import org.hibernate.annotations.SQLRestriction;

import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.shared.sync.ChangeTracked;

import lombok.*;

@Entity
@Table(schema = "visit", name = "visits", indexes = {
        @Index(name = "idx_visits_field_id_active", columnList = "field_id, active"),
        @Index(name = "idx_visits_cycle_id", columnList = "cycle_id")
}, uniqueConstraints = {
        // NULLs não colidem no Postgres: visita sem clientRequestId (web) segue livre.
        @UniqueConstraint(name = "uk_visits_usuario_client_request", columnNames = { "usuario_id", "client_request_id" })
})
@SQLRestriction("active = true")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VisitJpaEntity implements ChangeTracked {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "field_id", nullable = false)
    private Long fieldId;

    @Column(name = "cycle_id", nullable = false)
    private Long cycleId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "date", nullable = false)
    private LocalDate date;

    @Column(name = "hora_inicio", nullable = false)
    private LocalTime startTime;

    @Column(name = "data_fim")
    private LocalDate endDate;

    @Column(name = "hora_fim")
    private LocalTime endTime;

    @Column(name = "diagnostico", columnDefinition = "TEXT")
    private String diagnosis;

    @Column(name = "atividades", columnDefinition = "TEXT")
    private String activities;

    @Column(name = "proximas_etapas", columnDefinition = "TEXT")
    private String nextSteps;

    @Column(name = "fotos", columnDefinition = "TEXT")
    private String photos;

    @Column(name = "usuario_id", nullable = false)
    private String userId;

    @Column(name = "client_request_id")
    private UUID clientRequestId;

    /** Instante informado pelo aparelho para o início (relógio do app); auditoria, não regra. Nulo no web. */
    @Column(name = "occurred_at_client")
    private Instant occurredAtClient;

    /** Instante informado pelo aparelho para o fim da visita; nulo no web. */
    @Column(name = "finished_at_client")
    private Instant finishedAtClient;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private VisitStatus status;

    /**
     * Itens diagnósticos da visita com nível de severidade.
     * orphanRemoval=true garante que itens removidos do Set sejam deletados do banco.
     */
    @OneToMany(mappedBy = "visit", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private Set<VisitDiagnosticItemJpaEntity> diagnosticItems = new HashSet<>();

    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "deactivated_at")
    private LocalDateTime deactivatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = nowDateTime();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = nowDateTime();
    }
}
