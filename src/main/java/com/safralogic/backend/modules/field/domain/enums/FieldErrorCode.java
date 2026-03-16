package com.safralogic.backend.modules.field.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Códigos de erro do módulo Field (Talhão).
 */
@Getter
@RequiredArgsConstructor
public enum FieldErrorCode {

    // erros de criação
    FIELD_CREATION_FAILED("field.creation.failed"),

    // erros de busca
    FIELD_NOT_FOUND("field.not.found"),

    // erros de atualização
    FIELD_UPDATE_FAILED("field.update.failed"),

    // erros de deleção
    FIELD_DEACTIVATION_FAILED("field.deactivation.failed"),

    // erros de leitura
    FIELD_READ_FAILED("field.read.failed");

    private final String messageKey;
}
