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

    // CREATION
    PRODUCER_CREATION_FAILED("producer.creation.failed"),

    // READ
    PRODUCER_NOT_FOUND("producer.not.found"),
    PRODUCER_READ_FAILED("producer.read.failed"),

    // UPDATE
    PRODUCER_UPDATE_FAILED("producer.update.failed"),

    // DELETE
    PRODUCER_DEACTIVATION_FAILED("producer.deactivation.failed"),
    PRODUCER_HAS_ACTIVE_CYCLE("producer.has-active-cycle"),

    // VALIDATIONS
    EMAIL_ALREADY_EXISTS("producer.email.already.exists"),
    EMAIL_UNCHANGED("producer.email.unchanged"),
    DOCUMENT_ALREADY_EXISTS("producer.document.already.exists");

    private final String messageKey;
}
