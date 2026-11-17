package com.safralogic.backend.modules.alert.domain.model;

import java.time.LocalDate;

/**
 * A operação pendente como o módulo de alertas a enxerga: o suficiente para avisar e para levar até ela. O tipo
 * chega como o nome ({@code typeCode}) e o rótulo em português ({@code typeLabel}): o domínio dos alertas não
 * conhece o tipo do módulo de operações.
 */
public record OperationRef(
        Long operationId,
        String userId,
        Long fieldId,
        String fieldName,
        Long farmId,
        String farmName,
        String typeCode,
        String typeLabel,
        LocalDate date,
        /** Plantio pendente cujo retrato do ZARC diz que a data está fora da janela de plantio. */
        boolean zarcOutOfWindow) {
}
