package com.safralogic.backend.modules.cycle.domain.dto;

import java.time.LocalDate;

public record CreateCycleDomainRequest(
        Long fieldId,
        String name,
        LocalDate startDate
) {}
