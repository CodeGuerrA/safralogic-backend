package com.safralogic.backend.modules.ai.infrastructure.tools.dto;

import java.math.BigDecimal;

import com.safralogic.backend.modules.field.domain.entity.Field;

public record FieldSummary(
        String identification,
        BigDecimal area,
        String currentCrop,
        String soilType) {

    public static FieldSummary from(Field field) {
        return new FieldSummary(
                field.getIdentification(),
                field.getArea(),
                field.getCurrentCrop(),
                field.getSoilType());
    }
}
