package com.safralogic.backend.modules.ndvi.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum NdviErrorCode {
    NDVI_INVALID_PERIOD("ndvi.invalid-period");

    private final String messageKey;
}
