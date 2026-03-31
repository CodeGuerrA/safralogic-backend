package com.safralogic.backend.modules.producer.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.application.validator.ProducerDocumentUpdateValidator;
import com.safralogic.backend.modules.producer.application.validator.ProducerEmailUpdateValidator;
import com.safralogic.backend.modules.producer.domain.dto.request.UpdateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.modules.producer.domain.port.ProducerUpdatePort;
import com.safralogic.backend.shared.util.DocumentHashingUtil;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável pela atualização de dados de um produtor existente.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateProducerService {

    private final ProducerUpdatePort updatePort;
    private final ProducerEmailUpdateValidator emailUpdateValidator;
    private final ProducerDocumentUpdateValidator documentUpdateValidator;
    private final ProducerFindPort findPort;
    private final DocumentHashingUtil documentHashingUtil;

    /**
     * Atualiza os dados de um produtor existente.
     *
     * @param request dados para atualização
     * @return produtor atualizado
     * @throws ProducerNotFoundException se o produtor não existir ou estiver
     *                                   inativo
     */
    public Producer execute(UpdateProducerDomainRequest request) {
        log.info("Iniciando atualizacao de produtor: id={}, userId={}", request.id(), request.userId());

        Producer producer = findPort.findById(request.id(), request.userId())
                .orElseThrow(() -> new ProducerNotFoundException(ProducerErrorCode.PRODUCER_NOT_FOUND,
                        "Produtor não encontrado", request.id()));

        String hashedDocument = documentHashingUtil.hash(request.document());

        // Valida as mudanças de email e documento
        emailUpdateValidator.validate(producer, request.email());
        documentUpdateValidator.validate(producer, hashedDocument);

        producer.update(
                request.name(),
                request.email(),
                request.whatsapp(),
                hashedDocument,
                request.documentType());

        Producer updatedProducer = updatePort.update(producer);

        log.info("Produtor atualizado com sucesso: id={}", request.id());
        return updatedProducer;
    }
}
