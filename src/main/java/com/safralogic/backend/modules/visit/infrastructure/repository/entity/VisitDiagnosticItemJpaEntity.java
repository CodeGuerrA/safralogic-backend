package com.safralogic.backend.modules.visit.infrastructure.repository.entity;

import jakarta.persistence.*;

import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;

import lombok.*;

/**
 * JPA ENTITY: Item de diagnóstico da visita.
 * Tabela de relacionamento entre visitas e biblioteca agrícola.
 */
@Entity
@Table(name = "visit_diagnostic_items")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VisitDiagnosticItemJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "visit_id", nullable = false)
    private VisitJpaEntity visit;

    @Column(name = "agrilibrary_id", nullable = false)
    private Long agrilibraryId;

    @Enumerated(EnumType.STRING)
    @Column(name = "nivel", nullable = false, length = 20)
    private SeverityLevel nivel;
}
