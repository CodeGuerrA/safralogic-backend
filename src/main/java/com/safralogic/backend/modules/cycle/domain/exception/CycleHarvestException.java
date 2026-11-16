package com.safralogic.backend.modules.cycle.domain.exception;

import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.shared.exception.DomainRuleException;

import lombok.Getter;

/** Recusa da colheita lançada na safra; a API responde 400, como a toda recusa do domínio. */
@Getter
public class CycleHarvestException extends DomainRuleException {

    private final CycleErrorCode errorCode;

    public CycleHarvestException(CycleErrorCode errorCode, String message) {
        super(errorCode.getMessageKey(), message);
        this.errorCode = errorCode;
    }
}
