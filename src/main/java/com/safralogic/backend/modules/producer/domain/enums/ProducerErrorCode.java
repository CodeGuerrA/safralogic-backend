package com.safralogic.backend.modules.producer.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Códigos de erro para o módulo de Produtor.
 * Cada código mapeia para uma entrada no messages.properties.
 */
@Getter
@RequiredArgsConstructor
public enum ProducerErrorCode {

    // erros de criação
    PRODUCER_CREATION_FAILED("producer.creation.failed"),

    // erros de busca
    PRODUCER_NOT_FOUND("producer.not.found"),

    // erros de atualização
    PRODUCER_UPDATE_FAILED("producer.update.failed"),

    // erros de deleção
    PRODUCER_DELETION_FAILED("producer.deletion.failed"),

    EMAIL_ALREADY_EXISTS("producer.email.already.exists"),
    EMAIL_UNCHANGED("producer.email.unchanged");

    private final String messageKey;
}
