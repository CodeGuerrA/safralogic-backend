package com.safralogic.backend.modules.producer.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.producer.application.validator.ProducerDocumentValidator;
import com.safralogic.backend.modules.producer.application.validator.ProducerEmailValidator;
import com.safralogic.backend.modules.producer.domain.dto.request.CreateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerSavePort;
import com.safralogic.backend.shared.util.DocumentHashingUtil;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável pela criação de novos produtores.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CreateProducerService {

    private final ProducerSavePort savePort;
    private final ProducerEmailValidator emailValidator;
    private final ProducerDocumentValidator documentValidator;
    private final DocumentHashingUtil documentHashingUtil;

    /**
     * Cria um novo produtor e persiste no banco de dados.
     *
     * @param request dados para criação
     * @return produtor criado e persistido
     */
    public Producer execute(CreateProducerDomainRequest request) {
        log.info("Iniciando criação de produtor: {}", request.name());

        String email = emailValidator.validate(request.email());
        String hashedDocument = documentHashingUtil.hash(request.document());
        String document = documentValidator.validate(hashedDocument);
        Producer producer = Producer.builder()
                .name(request.name())
                .email(email)
                .whatsapp(request.whatsapp())
                .document(document)
                .documentType(request.documentType())
                .userId(request.userId())
                .build();

        Producer savedProducer = savePort.save(producer);

        log.info("Produtor criado com sucesso: id={}, nome={}", savedProducer.getId(), savedProducer.getName());
        return savedProducer;
    }

}
