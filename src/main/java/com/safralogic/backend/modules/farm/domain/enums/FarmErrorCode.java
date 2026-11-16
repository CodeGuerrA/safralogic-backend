package com.safralogic.backend.modules.farm.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Códigos de erro para o módulo de Fazenda.
 * Cada código mapeia para uma entrada no messages.properties.
 */
@Getter
@RequiredArgsConstructor
public enum FarmErrorCode {

    // erros de criação
    FARM_CREATION_FAILED("farm.creation.failed"),

    // erros de busca
    FARM_NOT_FOUND("farm.not.found"),

    // erros de atualização
    FARM_UPDATE_FAILED("farm.update.failed"),

    // erros de deleção
    FARM_DEACTIVATION_FAILED("farm.deactivation.failed"),
    FARM_HAS_ACTIVE_CYCLE("farm.has-active-cycle"),

    // erros de leitura
    FARM_READ_FAILED("farm.read.failed");

    private final String messageKey;
}
