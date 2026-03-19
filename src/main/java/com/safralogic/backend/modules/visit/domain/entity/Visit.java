package com.safralogic.backend.modules.visit.domain.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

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

    // Se NÃO tiver @Builder.Default, o Builder colocará NULL aqui por padrão.
    // Com a anotação, ele garante que sempre teremos uma lista vazia pronta para
    // uso, evita nullpointerExcpetion
    @Builder.Default
    private List<VisitDiagnosticItem> items = new ArrayList<>();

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
