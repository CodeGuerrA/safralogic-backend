package com.safralogic.backend.modules.alert.infrastructure.repository.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.*;

import com.safralogic.backend.modules.alert.domain.enums.AlertSeverity;
import com.safralogic.backend.modules.alert.domain.enums.AlertType;
import com.safralogic.backend.modules.alert.infrastructure.repository.converter.AlertSeverityConverter;
import com.safralogic.backend.modules.alert.infrastructure.repository.converter.AlertTypeConverter;

import lombok.*;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

/**
 * Tabela {@code alerts}. Talhão, fazenda e operação ficam como número simples, sem chave estrangeira: o
 * alerta é um aviso do dia e não pode impedir (nem sumir junto com) a exclusão do objeto que ele cita.
 *
 * O índice único (usuário, chave) é a garantia final de que a rotina não duplica aviso, mesmo que duas
 * instâncias rodem juntas. O índice de listagem serve à consulta "abertos do usuário, não lidos primeiro".
 */
@Entity
@Table(schema = "alert", name = "alerts", indexes = {
        @Index(name = "idx_alerts_user_resolved_read", columnList = "user_id, resolved_at, read_at")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_alerts_user_dedupe_key", columnNames = { "user_id", "dedupe_key" })
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AlertJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Sub do token do Keycloak (UUID de 36 caracteres). */
    @Column(name = "user_id", nullable = false, length = 64)
    private String userId;

    @Convert(converter = AlertTypeConverter.class)
    @Column(nullable = false, length = 30)
    private AlertType type;

    @Convert(converter = AlertSeverityConverter.class)
    @Column(nullable = false, length = 10)
    private AlertSeverity severity;

    @Column(nullable = false, length = 600)
    private String message;

    @Column(name = "farm_id")
    private Long farmId;

    @Column(name = "farm_name", length = 255)
    private String farmName;

    @Column(name = "field_id")
    private Long fieldId;

    @Column(name = "field_name", length = 255)
    private String fieldName;

    @Column(name = "operation_id")
    private Long operationId;

    @Column(name = "reference_date")
    private LocalDate referenceDate;

    @Column(name = "dedupe_key", nullable = false, length = 160)
    private String dedupeKey;

    @Column(name = "read_at")
    private LocalDateTime readAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = nowDateTime();
        }
    }
}
