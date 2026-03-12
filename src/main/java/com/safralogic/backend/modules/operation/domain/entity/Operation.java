package com.safralogic.backend.modules.operation.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

/**
 * Entidade de domínio para Operação.
 * Representa os agendamentos e registros de atividades nos talhões.
 */
@Getter
@Setter
@Builder
public class Operation {

    private Long id;
    private Long fieldId;
    private OperationType type;
    
    // Novas dependencias (Pendente Trello)
    private String cycleId; // String no frontend para 'current' etc
    
    @Builder.Default
    private OperationStatus status = OperationStatus.PENDING;
    
    private Integer carenciaDias;
    private LocalDate carenciaFim;
    private String reentrada;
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

    public void deactivate() {
        this.active = false;
        this.deactivatedAt = LocalDateTime.now();
    }
}
