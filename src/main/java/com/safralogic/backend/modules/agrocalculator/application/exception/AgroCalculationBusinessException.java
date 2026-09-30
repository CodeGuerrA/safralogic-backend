package com.safralogic.backend.modules.agrocalculator.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public class AgroCalculationBusinessException extends BusinessException {

    private final AgroCalculationErrorCode agroCalculationErrorCode;

    private static HttpStatus resolveStatus(AgroCalculationErrorCode code) {
        return switch (code) {
            case AGRO_CALCULATION_ZERO_TOTAL_CEC,
                    AGRO_CALCULATION_NEGATIVE_VALUE,
                    AGRO_CALCULATION_MISSING_VALUE,
                    AGRO_CALCULATION_OUT_OF_RANGE,
                    SOIL_CALCULATION_ORIGIN_MISMATCH -> HttpStatus.BAD_REQUEST;
            case SOIL_CALCULATION_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case SOIL_CALCULATION_SAVE_FAILED -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    public AgroCalculationBusinessException(AgroCalculationErrorCode code, String message) {
        super(code.getMessageKey(), message, resolveStatus(code));
        this.agroCalculationErrorCode = code;
    }
}
