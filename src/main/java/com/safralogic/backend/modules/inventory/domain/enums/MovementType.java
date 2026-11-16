package com.safralogic.backend.modules.inventory.domain.enums;

/**
 * Tipo de lançamento do extrato. O sinal da quantidade acompanha o tipo: ENTRY e REVERSAL somam,
 * OUTPUT subtrai e ADJUSTMENT pode ser dos dois lados.
 */
public enum MovementType {
    ENTRY, OUTPUT, ADJUSTMENT, REVERSAL
}
