package com.safralogic.backend.modules.field.domain.dto.response;

import java.math.BigDecimal;

public record FieldResponseDetails(String identification,
        BigDecimal area,
        String currentCrop,
        String soilType) {
}
