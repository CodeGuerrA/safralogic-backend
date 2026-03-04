package com.safralogic.backend.modules.farm.application.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando uma fazenda não é encontrada pelo ID.
 */
public class FarmNotFoundException extends BusinessException {

    public FarmNotFoundException(Long farmId) {
        super(FarmErrorCode.FARM_NOT_FOUND.getMessageKey(), "Fazenda nao encontrada", HttpStatus.NOT_FOUND);
        if (farmId != null) {
            addMetadata("farmId", farmId);
        }
    }
}
