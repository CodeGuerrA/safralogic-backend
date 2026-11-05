package com.safralogic.backend.modules.field.domain.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import com.safralogic.backend.modules.field.application.exception.FieldBusinessException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * ENTIDADE DE DOMÍNIO: Representa um Talhão (Field) de uma Fazenda.
 * Objeto puro (POJO), sem anotações de infraestrutura ou frameworks.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Field {

    private Long id;
    private Long farmId;
    private String identification;
    private BigDecimal area;
    private String currentCrop; // Opcional
    private String soilType;

    @Builder.Default
    private boolean active = true;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deactivatedAt;

    /** Quem criou o talhão (sub do token); nulo nos antigos. Dono da chave de idempotência. */
    private String createdBy;

    /** Identificador de envio do app offline (idempotência da criação); nulo no web. */
    private UUID clientRequestId;

    public boolean isFromFarm(Long farmId) {
        return this.farmId != null && this.farmId.equals(farmId);
    }

    public void update(String identification, BigDecimal area, String currentCrop, String soilType) {
        if (area != null && area.compareTo(BigDecimal.ZERO) < 0) {
            throw new FieldBusinessException(FieldErrorCode.FIELD_UPDATE_FAILED, "Área não pode ser negativa", this.id);
        }
        this.identification = identification;
        this.area = area;
        this.currentCrop = currentCrop;
        this.soilType = soilType;
        this.updatedAt = nowDateTime();
    }

    public void deactivate() {
        this.active = false;
        this.deactivatedAt = nowDateTime();
    }
}
