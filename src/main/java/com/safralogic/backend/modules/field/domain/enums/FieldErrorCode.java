package com.safralogic.backend.modules.field.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Códigos de erro do módulo Field (Talhão).
 */
@Getter
@RequiredArgsConstructor
public enum FieldErrorCode {

    FIELD_NOT_FOUND("error.field.not_found"),
    FIELD_PERSISTENCE_ERROR("error.field.persistence");

    private final String messageKey;
}
