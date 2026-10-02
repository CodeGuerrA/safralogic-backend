package com.safralogic.backend.modules.agrocalculator.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AgroCalculationErrorCode {

    AGRO_CALCULATION_ZERO_TOTAL_CEC("agro-calculation.zero-total-cec"),
    AGRO_CALCULATION_NEGATIVE_VALUE("agro-calculation.negative-value"),
    AGRO_CALCULATION_MISSING_VALUE("agro-calculation.missing-value"),
    AGRO_CALCULATION_OUT_OF_RANGE("agro-calculation.out-of-range"),
    SOIL_CALCULATION_NOT_FOUND("soil-calculation.not-found"),
    SOIL_CALCULATION_SAVE_FAILED("soil-calculation.save-failed"),
    SOIL_CALCULATION_ORIGIN_MISMATCH("soil-calculation.origin-mismatch");

    private final String messageKey;
}
