package com.safralogic.backend.modules.producer.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.producer.application.validator.ProducerDocumentValidator;
import com.safralogic.backend.modules.producer.application.validator.ProducerEmailValidator;
import com.safralogic.backend.modules.producer.domain.dto.request.CreateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.modules.producer.domain.port.ProducerSavePort;
import com.safralogic.backend.modules.user.domain.service.EmailNormalizer;
import com.safralogic.backend.shared.util.DocumentHashingUtil;

import com.safralogic.backend.shared.sync.IdempotentCreation;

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
    private final ProducerFindPort findPort;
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
        // Com clientRequestId o reenvio devolve o produtor da primeira vez ANTES dos validadores de
        // e-mail e documento, que recusariam o próprio reenvio. Sem @Transactional (ver IdempotentCreation).
        return IdempotentCreation.run(request.clientRequestId(),
                () -> findPort.findByUserIdAndClientRequestId(request.userId(), request.clientRequestId()),
                existing -> true, // o alvo é o próprio usuário: não há outro pai a comparar
                () -> create(request)).value();
    }

    private Producer create(CreateProducerDomainRequest request) {
        // Normaliza antes de validar e de gravar, como a edição: "A@x.com" e "a@x.com " são o mesmo e-mail.
        String email = emailValidator.validate(EmailNormalizer.normalize(request.email()), request.userId());
        String hashedDocument = documentHashingUtil.hash(request.document());
        String document = documentValidator.validate(hashedDocument, request.userId());
        Producer producer = Producer.builder()
                .name(request.name())
                .email(email)
                .whatsapp(request.whatsapp())
                .document(document)
                .documentType(request.documentType())
                .userId(request.userId())
                .clientRequestId(request.clientRequestId())
                .build();

        Producer savedProducer = savePort.save(producer);

        log.info("Produtor criado com sucesso: id={}, nome={}", savedProducer.getId(), savedProducer.getName());
        return savedProducer;
    }

}
