package com.safralogic.backend.modules.producer.application.validator;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.application.exception.ProducerBusinessException;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.ProducerExistencePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class ProducerDocumentValidator {

    private final ProducerExistencePort producerExistencePort;

    public String validate(String document, String userId) {
        log.debug("Validando documento: {}", document);
        if (producerExistencePort.existsByDocumentAndUserId(document, userId)) {
            log.warn("Validação falhou: documento já cadastrado no sistema");
            throw new ProducerBusinessException(
                    ProducerErrorCode.DOCUMENT_ALREADY_EXISTS,
                    "Documento já cadastrado na sua carteira",
                    document);
        } else {
            return document;
        }
    }
}
