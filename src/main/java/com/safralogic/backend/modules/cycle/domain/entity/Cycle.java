package com.safralogic.backend.modules.cycle.domain.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Cycle {

    private Long id;
    private Long fieldId;
    private String name;
    private String culture;
    private LocalDate startDate;
    private LocalDate endDate;

    @Builder.Default
    private CycleStatus status = CycleStatus.ACTIVE;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** Quem iniciou a safra (sub do token); nulo nas safras antigas. Dono da chave de idempotência. */
    private String createdBy;

    /** Identificador de envio do app offline; nulo no web. */
    private UUID clientRequestId;

    /** Regra única de encerramento: situação concluída e data de término. */
    public void complete(LocalDate endDate) {
        this.status = CycleStatus.COMPLETED;
        this.endDate = endDate;
    }

    public boolean isFromField(Long fieldId) {
        return this.fieldId != null && this.fieldId.equals(fieldId);
    }
}
