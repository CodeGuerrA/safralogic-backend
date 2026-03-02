package com.safralogic.backend.modules.farm.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;

/**
 * Exceção lançada quando uma fazenda não é encontrada pelo ID.
 */
public class FarmNotFoundException extends FarmException {

    public FarmNotFoundException(Long farmId) {
        super(FarmErrorCode.FARM_NOT_FOUND.getMessageKey(),
                "Fazenda nao encontrada",
                HttpStatus.NOT_FOUND,
                farmId);
    }
}
