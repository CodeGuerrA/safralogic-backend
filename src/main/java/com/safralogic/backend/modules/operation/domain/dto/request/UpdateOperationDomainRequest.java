package com.safralogic.backend.modules.operation.domain.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;

public record UpdateOperationDomainRequest(
                Long id,
                Long fieldId,
                Long cycleId,
                OperationType type,
                LocalDate date,
                LocalTime time,
                BigDecimal area,
                String equipment,
                String operator,
                String productDescription,
                String dosage,
                String cropVariety,
                BigDecimal estimatedYield,
                BigDecimal grainMoisture,
                String destination,
                String userId,
                BigDecimal cost) {
}
