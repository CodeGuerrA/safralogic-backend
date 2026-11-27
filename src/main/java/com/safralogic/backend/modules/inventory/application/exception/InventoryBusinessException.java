package com.safralogic.backend.modules.inventory.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.inventory.domain.enums.InventoryErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/** Falha de negócio ou técnica do estoque, com o status HTTP que o código pede. */
@Getter
public class InventoryBusinessException extends BusinessException {

    private final InventoryErrorCode inventoryErrorCode;

    private static HttpStatus resolveStatus(InventoryErrorCode errorCode) {
        return switch (errorCode) {
            case INVENTORY_ITEM_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case INVENTORY_ITEM_NAME_TAKEN, INVENTORY_ITEM_IN_USE, INVENTORY_MOVEMENT_ALREADY_REVERSED,
                 INVENTORY_BALANCE_CHANGED ->
                HttpStatus.CONFLICT;
            case INVENTORY_INSUFFICIENT_STOCK -> HttpStatus.UNPROCESSABLE_ENTITY;
            case INVENTORY_PERSISTENCE_FAILED -> HttpStatus.INTERNAL_SERVER_ERROR;
            default -> HttpStatus.BAD_REQUEST;
        };
    }

    public InventoryBusinessException(InventoryErrorCode errorCode, String message) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.inventoryErrorCode = errorCode;
    }

    public InventoryBusinessException(InventoryErrorCode errorCode, String message, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.inventoryErrorCode = errorCode;
    }

    /** Código estável para o app e a tela decidirem sem ler o texto. */
    @Override
    public String getPublicCode() {
        return inventoryErrorCode == InventoryErrorCode.INVENTORY_INSUFFICIENT_STOCK ? inventoryErrorCode.name()
                : null;
    }
}
