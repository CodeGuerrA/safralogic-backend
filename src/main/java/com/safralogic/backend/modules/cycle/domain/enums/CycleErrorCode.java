package com.safralogic.backend.modules.cycle.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CycleErrorCode {

    CYCLE_NOT_FOUND("cycle.not-found"),
    CYCLE_ACTIVE_ALREADY_EXISTS("cycle.active-already-exists"),
    CYCLE_ALREADY_COMPLETED("cycle.already-completed"),
    CYCLE_INVALID_DATE("cycle.invalid-date"),
    CYCLE_PERSISTENCE_ERROR("cycle.persistence-error"),
    CYCLE_FIELD_HAS_NO_CROP("cycle.field-has-no-crop");

    private final String messageKey;
}
