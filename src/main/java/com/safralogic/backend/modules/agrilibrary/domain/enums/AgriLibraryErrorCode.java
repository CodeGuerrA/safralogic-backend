package com.safralogic.backend.modules.agrilibrary.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Códigos de erro para o módulo de Biblioteca Agrícola (Pragas, Doenças,
 * Deficiências).
 * Cada código mapeia para uma entrada no messages.properties.
 */
@Getter
@RequiredArgsConstructor
public enum AgriLibraryErrorCode {

    // erros de criação
    AGRILIBRARY_CREATION_FAILED("agrilibrary.creation.failed"),

    // erros de busca
    AGRILIBRARY_NOT_FOUND("agrilibrary.not.found"),

    // nome repetido entre os itens ativos do mesmo usuário (409)
    AGRILIBRARY_NAME_ALREADY_EXISTS("agrilibrary.name.already.exists"),

    // erros de atualização
    AGRILIBRARY_UPDATE_FAILED("agrilibrary.update.failed"),

    // erros de deleção
    AGRILIBRARY_DEACTIVATION_FAILED("agrilibrary.deactivation.failed"),

    // erros de leitura
    AGRILIBRARY_READ_FAILED("agrilibrary.read.failed");

    private final String messageKey;
}
