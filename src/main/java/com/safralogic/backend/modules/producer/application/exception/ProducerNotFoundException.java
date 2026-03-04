package com.safralogic.backend.modules.producer.application.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando um produtor não é encontrado pelo ID.
 */
public class ProducerNotFoundException extends BusinessException {

    public ProducerNotFoundException(Long producerId) {
        super(ProducerErrorCode.PRODUCER_NOT_FOUND.getMessageKey(), "Produtor nao encontrado", HttpStatus.NOT_FOUND);
        if (producerId != null) {
            addMetadata("producerId", producerId);
        }
    }
}
