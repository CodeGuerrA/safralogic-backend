package com.safralogic.backend.modules.producer.application.validator;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.application.exception.ProducerBusinessException;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.ProducerExistencePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class ProducerDocumentUpdateValidator {

    private final ProducerExistencePort producerExistencePort;

    public void validate(Producer producer, String newDocument) {
        if (newDocument == null || newDocument.isBlank()) {
            return;
        }

        // Se o documento não mudou, não precisa validar duplicidade
        if (newDocument.equals(producer.getDocument())) {
            return;
        }

        log.debug("Validando novo documento para produtor {}: {}", producer.getId(), newDocument);
        if (producerExistencePort.existsByDocumentAndUserId(newDocument, producer.getUserId())) {
            log.warn("Validação falhou: documento já cadastrado para outro produtor");
            throw new ProducerBusinessException(
                    ProducerErrorCode.DOCUMENT_ALREADY_EXISTS,
                    "Documento já cadastrado na sua carteira",
                    newDocument);
        }
    }
}
