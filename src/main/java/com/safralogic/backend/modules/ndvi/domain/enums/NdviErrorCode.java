package com.safralogic.backend.modules.ndvi.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum NdviErrorCode {
    NDVI_INVALID_PERIOD("ndvi.invalid-period"),
    NDVI_TOO_MANY_REQUESTS("ndvi.too-many-requests");

    private final String messageKey;
}
