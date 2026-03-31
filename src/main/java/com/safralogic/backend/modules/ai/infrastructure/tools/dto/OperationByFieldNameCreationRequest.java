package com.safralogic.backend.modules.ai.infrastructure.tools.dto;

import java.math.BigDecimal;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;

/**
 * Requisito para agendar uma operação via ferramenta de IA, identificando o
 * talhão apenas pelo nome.
 */
public record OperationByFieldNameCreationRequest(
        String fieldName,
        OperationType type,
        String date,
        String time,
        BigDecimal area,
        String equipment,
        String operator,
        String productDescription,
        String dosage,
        String cropVariety,
        BigDecimal estimatedYield,
        BigDecimal grainMoisture,
        String destination,
        String userId) {
}
