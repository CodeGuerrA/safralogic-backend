package com.safralogic.backend.modules.cycle.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CycleErrorCode {

    CYCLE_ACTIVE_ALREADY_EXISTS("cycle.active-already-exists"),
    CYCLE_CREATE_FAILED("cycle.create-failed"),
    CYCLE_READ_FAILED("cycle.read-failed"),
    CYCLE_ALREADY_COMPLETED("cycle.already-completed"),
    CYCLE_FIELD_HAS_NO_CROP("cycle.field-has-no-crop"),
    CYCLE_NOT_FOUND("cycle.not-found"),
    CYCLE_NOT_FOUND_BY_FIELD_ID("cycle.not-found-by-field-id"),
    CYCLE_HAS_OPEN_VISITS("cycle.has-open-visits"),
    CYCLE_HAS_PENDING_OPERATIONS("cycle.has-pending-operations"),
    CYCLE_HARVEST_AREA_EXCEEDS_FIELD("cycle.harvest-area-exceeds-field"),
    CYCLE_HARVEST_INVALID_VALUE("cycle.harvest-invalid-value"),
    CYCLE_EXPECTED_PRICE_NOT_POSITIVE("cycle.expected-price-not-positive"),
    CYCLE_CONCURRENT_MODIFICATION("cycle.concurrent-modification"),

    /** Safra encerrada é só leitura: nada que pertence a ela se cria, altera, exclui, finaliza nem reabre. */
    CYCLE_READ_ONLY("cycle.read-only");

    private final String messageKey;
}
