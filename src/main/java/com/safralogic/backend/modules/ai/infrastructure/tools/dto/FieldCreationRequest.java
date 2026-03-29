package com.safralogic.backend.modules.ai.infrastructure.tools.dto;

import java.math.BigDecimal;

public record FieldCreationRequest(
        String farmName,
        String identification,
        BigDecimal area,
        String currentCrop,
        String soilType,
        String userId) {

}
