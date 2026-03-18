package com.safralogic.backend.modules.cycle.domain.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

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
}
