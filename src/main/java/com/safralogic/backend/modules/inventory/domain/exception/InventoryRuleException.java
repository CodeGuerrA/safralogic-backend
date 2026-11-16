package com.safralogic.backend.modules.inventory.domain.exception;

import com.safralogic.backend.modules.inventory.domain.enums.InventoryErrorCode;
import com.safralogic.backend.shared.exception.DomainRuleException;

import lombok.Getter;

/** Recusa do próprio insumo (quantidade inválida, saldo que não cobre a saída): a API responde 400. */
@Getter
public class InventoryRuleException extends DomainRuleException {

    private final InventoryErrorCode errorCode;

    public InventoryRuleException(InventoryErrorCode errorCode, String message) {
        super(errorCode.getMessageKey(), message);
        this.errorCode = errorCode;
    }
}
