package com.safralogic.backend.modules.producer.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;

/**
 * Exceção lançada quando um produtor não é encontrado pelo ID.
 */
public class ProducerNotFoundException extends ProducerException {

    public ProducerNotFoundException(Long producerId) {
        super(ProducerErrorCode.PRODUCER_NOT_FOUND.getMessageKey(),
                "Produtor nao encontrado",
                HttpStatus.NOT_FOUND,
                producerId);
    }
}
