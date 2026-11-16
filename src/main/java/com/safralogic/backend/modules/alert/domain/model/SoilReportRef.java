package com.safralogic.backend.modules.alert.domain.model;

import java.time.LocalDate;

/** O laudo de solo mais recente de um talhão, com o dono e os nomes para o aviso. */
public record SoilReportRef(
        Long fieldId,
        String fieldName,
        Long farmId,
        String farmName,
        String userId,
        LocalDate reportDate) {
}
