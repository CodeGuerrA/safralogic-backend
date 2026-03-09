package com.safralogic.backend.modules.field.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.*;

/**
 * ENTIDADE DE DOMÍNIO: Representa um Talhão (Field) de uma Fazenda.
 * Objeto puro (POJO), sem anotações de infraestrutura ou frameworks.
 */
@Getter
@Setter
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

    public void deactivate() {
        this.active = false;
        this.deactivatedAt = LocalDateTime.now();
    }
}
