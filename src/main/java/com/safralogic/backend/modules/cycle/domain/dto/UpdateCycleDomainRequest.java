package com.safralogic.backend.modules.cycle.domain.dto;

import java.time.LocalDate;

import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;

public record UpdateCycleDomainRequest(
        Long cycleId,
        String name,
        LocalDate startDate,
        CycleStatus status
) {}
