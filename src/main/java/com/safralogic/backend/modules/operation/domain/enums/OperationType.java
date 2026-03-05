package com.safralogic.backend.modules.operation.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Define os tipos de operação disponíveis no agro.
 */
@Getter
@RequiredArgsConstructor
public enum OperationType {
    PLANTING("Plantio"),
    SPRAYING("Pulverização"),
    FERTILIZING("Adubação"),
    HARVESTING("Colheita"),
    LIMING("Calagem"),
    OTHER("Outro");

    private final String description;
}
