package com.safralogic.backend.modules.visit.domain.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Visit {

    private Long id;
    private Long fieldId;
    private Long cycleId;
    private String title;
    private LocalDate date;
    private LocalTime horaInicio;
    private LocalTime horaFim;
    private String diagnostico;
    private String atividades;
    private String diagnosticos;
    private String proximasEtapas;
    private String fotos;
    private String usuarioId;

    @Builder.Default
    private VisitStatus status = VisitStatus.OPEN;

    @Builder.Default
    private boolean active = true;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deactivatedAt;

    public void deactivate() {
        this.active = false;
        this.deactivatedAt = LocalDateTime.now();
    }

    public void finish() {
        this.status = VisitStatus.FINALIZED;
        this.horaFim = LocalTime.now();
    }
}
