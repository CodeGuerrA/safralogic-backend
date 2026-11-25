package com.safralogic.backend.modules.agrocalculator.infrastructure.repository.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.List;
import java.util.Map;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.*;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilReportOrigin;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.converter.AgronomicMethodConverter;

import lombok.*;

/**
 * Histórico de cálculos agronômicos do talhão.
 *
 * Entrada e resultado ficam em jsonb porque cada método tem um conjunto
 * diferente de campos; colunas tipadas para os três dariam uma tabela larga e
 * quase toda nula, e o registro é lido como um todo, nunca filtrado por campo
 * interno.
 */
@Entity
@Table(schema = "agrocalculator", name = "soil_calculations", indexes = {
        @Index(name = "idx_soil_calculations_field_id", columnList = "field_id"),
        @Index(name = "idx_soil_calculations_soil_analysis_id", columnList = "soil_analysis_id"),
        @Index(name = "idx_soil_calculations_cycle_id", columnList = "cycle_id")
}, uniqueConstraints = {
        // NULLs não colidem no Postgres: cálculo sem clientRequestId (web) segue livre.
        @UniqueConstraint(name = "uk_soil_calculations_created_by_client_request", columnNames = { "created_by", "client_request_id" })
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SoilCalculationJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "field_id", nullable = false, updatable = false)
    private Long fieldId;

    @Column(name = "cycle_id", updatable = false)
    private Long cycleId;

    // Converter em vez de @Enumerated: evita o CHECK gerado pelo Hibernate (ver AgronomicMethodConverter).
    @Convert(converter = AgronomicMethodConverter.class)
    @Column(name = "method", nullable = false, length = 60, updatable = false)
    private AgronomicMethod method;

    @Column(name = "method_name", nullable = false, length = 200, updatable = false)
    private String methodName;

    @Column(name = "formula", nullable = false, length = 500, updatable = false)
    private String formula;

    @Column(name = "source", nullable = false, length = 1000, updatable = false)
    private String source;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "input", nullable = false, updatable = false)
    private Map<String, Object> input;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "result", nullable = false, updatable = false)
    private Map<String, Object> result;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "assumptions", updatable = false)
    private List<String> assumptions;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "report_origin", updatable = false)
    private SoilReportOrigin reportOrigin;

    // Boolean (não boolean): a coluna entra por ddl-auto em tabela com linhas; nulo = manual.
    @Column(name = "generated_automatically", updatable = false)
    private Boolean generatedAutomatically;

    /** Cópia do laudo de origem só para consulta: reprocessar o laudo troca os automáticos dele. */
    @Column(name = "soil_analysis_id", updatable = false)
    private Long soilAnalysisId;

    @Column(name = "created_by", nullable = false, length = 120, updatable = false)
    private String createdBy;

    // Coluna anulável: com ddl-auto=update entra sem reescrever a tabela; linhas antigas ficam nulas.
    @Column(name = "client_request_id", updatable = false)
    private UUID clientRequestId;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = nowDateTime();
        this.soilAnalysisId = reportOrigin == null ? null : reportOrigin.soilAnalysisId();
    }
}
