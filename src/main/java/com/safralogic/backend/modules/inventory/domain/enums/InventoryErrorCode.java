package com.safralogic.backend.modules.inventory.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Códigos de erro do estoque; cada um aponta para uma entrada do messages.properties. */
@Getter
@RequiredArgsConstructor
public enum InventoryErrorCode {

    INVENTORY_ITEM_NOT_FOUND("inventory.item.not-found"),
    INVENTORY_ITEM_NAME_TAKEN("inventory.item.name-taken"),
    INVENTORY_ITEM_IN_USE("inventory.item.in-use"),
    INVENTORY_INSUFFICIENT_STOCK("inventory.insufficient-stock"),
    INVENTORY_OPERATION_COMPLETED("inventory.operation-completed"),
    INVENTORY_INVALID_QUANTITY("inventory.invalid-quantity"),
    INVENTORY_INVALID_COST("inventory.invalid-cost"),
    INVENTORY_INITIAL_STOCK_INCOMPLETE("inventory.initial-stock-incomplete"),
    INVENTORY_ADJUSTMENT_NO_CHANGE("inventory.adjustment-no-change"),
    INVENTORY_DUPLICATE_INPUT("inventory.duplicate-input"),
    INVENTORY_MOVEMENT_ALREADY_REVERSED("inventory.movement-already-reversed"),
    INVENTORY_BALANCE_CHANGED("inventory.balance-changed"),
    INVENTORY_FUTURE_DATE("inventory.future-date"),
    INVENTORY_PERSISTENCE_FAILED("inventory.persistence-failed");

    private final String messageKey;
}
