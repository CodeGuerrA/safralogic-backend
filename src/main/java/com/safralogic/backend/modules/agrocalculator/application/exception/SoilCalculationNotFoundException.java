package com.safralogic.backend.modules.agrocalculator.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public class SoilCalculationNotFoundException extends BusinessException {

    private final AgroCalculationErrorCode agroCalculationErrorCode;

    public SoilCalculationNotFoundException(Long id) {
        super(AgroCalculationErrorCode.SOIL_CALCULATION_NOT_FOUND.getMessageKey(),
                "Cálculo agronômico não encontrado: id=" + id, HttpStatus.NOT_FOUND);
        this.agroCalculationErrorCode = AgroCalculationErrorCode.SOIL_CALCULATION_NOT_FOUND;
        addMetadata("id", id);
    }
}
