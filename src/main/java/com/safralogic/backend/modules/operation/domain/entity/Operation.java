package com.safralogic.backend.modules.operation.domain.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import com.safralogic.backend.modules.operation.domain.dto.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Entidade de domínio para Operação.
 * Representa os agendamentos e registros de atividades nos talhões.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Operation {

    private Long id;
    private Long fieldId;
    private OperationType type;

    // Novas dependencias (Pendente Trello)
    private String cycleId; // String no frontend para 'current' etc

    @Builder.Default
    private OperationStatus status = OperationStatus.PENDING;

    private Long visitaVinculada;

    // Default Fields
    private LocalDate date;
    private LocalTime time;
    private BigDecimal area;
    private String equipment;
    private String operator;

    // Default specific Fields
    private String productDescription;
    private String dosage;

    // Harvesting specific Fields
    private String cropVariety;
    private BigDecimal estimatedYield;
    private BigDecimal grainMoisture;
    private String destination;

    @Builder.Default
    private boolean active = true;

    private LocalDateTime deactivatedAt;

    /**
     * Valida formalmente a consistência do objeto mantendo
     * integridade se é Colheita vs Outros.
     *
     * NOTA: Essa operação de negócio zera campos incongruentes (KISS).
     */
    public void sanitizeFieldsByType() {
        if (OperationType.HARVESTING.equals(this.type)) {
            this.productDescription = null;
            this.dosage = null;
        } else {
            this.cropVariety = null;
            this.estimatedYield = null;
            this.grainMoisture = null;
            this.destination = null;
        }
    }

    public void update(UpdateOperationDomainRequest request) {
        this.fieldId = request.fieldId();
        this.type = request.type();
        this.cycleId = request.cycleId();
        this.date = request.date();
        this.time = request.time();
        this.area = request.area();
        this.equipment = request.equipment();
        this.operator = request.operator();
        this.productDescription = request.productDescription();
        this.dosage = request.dosage();
        this.cropVariety = request.cropVariety();
        this.estimatedYield = request.estimatedYield();
        this.grainMoisture = request.grainMoisture();
        this.destination = request.destination();

        // Garante a integridade limpando campos que não pertencem ao novo tipo (se
        // mudar)
        this.sanitizeFieldsByType();
    }

    public void complete() {
        this.status = OperationStatus.COMPLETED;
    }

    public void deactivate() {
        this.active = false;
        this.deactivatedAt = nowDateTime();
    }
}
