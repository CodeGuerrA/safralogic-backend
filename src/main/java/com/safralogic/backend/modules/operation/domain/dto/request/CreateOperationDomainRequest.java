package com.safralogic.backend.modules.operation.domain.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;

public record CreateOperationDomainRequest(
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
                UUID clientRequestId,
                BigDecimal cost) {

        /** Sem identificador de envio nem custo (assistente de IA): a criação não é deduplicada. */
        public CreateOperationDomainRequest(Long fieldId, Long cycleId, OperationType type, LocalDate date,
                        LocalTime time, BigDecimal area, String equipment, String operator, String productDescription,
                        String dosage, String cropVariety, BigDecimal estimatedYield, BigDecimal grainMoisture,
                        String destination, String userId) {
                this(fieldId, cycleId, type, date, time, area, equipment, operator, productDescription, dosage,
                                cropVariety, estimatedYield, grainMoisture, destination, userId, null, null);
        }
}
