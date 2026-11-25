package com.safralogic.backend.modules.visit.infrastructure.repository.entity;

import jakarta.persistence.*;

import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity.AgriculturalLibraryJpaEntity;
import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;

import lombok.*;

@Entity
@Table(schema = "visit", name = "visit_diagnostic_item", indexes = {
        @Index(name = "idx_visit_diagnostic_item_visit_id", columnList = "visit_id")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VisitDiagnosticItemJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "visit_id", nullable = false, foreignKey = @ForeignKey(name = "fk_visit_diagnostic_item_visit"))
    private VisitJpaEntity visit;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "agrilibrary_id", nullable = false, foreignKey = @ForeignKey(name = "fk_visit_diagnostic_item_agrilibrary"))
    private AgriculturalLibraryJpaEntity agriLibrary;

    @Enumerated(EnumType.STRING)
    @Column(name = "nivel", nullable = false, length = 20)
    private SeverityLevel severity;
}
