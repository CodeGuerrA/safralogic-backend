package com.safralogic.backend.modules.alert.api.dto.response;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.safralogic.backend.modules.alert.domain.enums.AlertSeverity;
import com.safralogic.backend.modules.alert.domain.enums.AlertType;

public record AlertResponse(
        Long id,
        AlertType type,
        AlertSeverity severity,
        String message,
        Long farmId,
        String farmName,
        Long fieldId,
        String fieldName,
        Long operationId,
        LocalDate referenceDate,
        Integer daysLate,
        boolean read,
        boolean resolved,
        LocalDateTime readAt,
        LocalDateTime resolvedAt,
        LocalDateTime createdAt) {
}
