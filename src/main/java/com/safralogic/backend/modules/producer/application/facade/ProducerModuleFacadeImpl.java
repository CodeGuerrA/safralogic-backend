package com.safralogic.backend.modules.producer.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.application.service.*;
import com.safralogic.backend.modules.producer.domain.dto.CreateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.dto.UpdateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.entity.Producer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Implementação da Facade do módulo Producer.
 * Orquestra os services individuais para cada operação CRUD.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProducerModuleFacadeImpl implements ProducerModuleFacade {

    private final CreateProducerService createProducerService;
    private final FindProducerService findProducerService;
    private final ListProducerService listProducerService;
    private final UpdateProducerService updateProducerService;
    private final DeleteProducerService deleteProducerService;
    private final SearchProducerService searchProducerService;
    private final DeactivateProducersByUserIdService deactivateProducersByUserIdService;

    @Override
    public Producer createProducer(CreateProducerDomainRequest request) {
        log.info("Facade: delegando criacao de produtor para o usuário {}", request.userId());
        return createProducerService.execute(request);
    }

    @Override
    public Producer findProducerById(Long id, String userId) {
        log.info("Facade: delegando busca de produtor: id={}, userId={}", id, userId);
        return findProducerService.execute(id, userId);
    }

    @Override
    public Page<Producer> listProducers(String userId, Pageable pageable) {
        log.info("Facade: delegando listagem de produtores para o usuário {}", userId);
        return listProducerService.execute(userId, pageable);
    }

    @Override
    public Producer updateProducer(UpdateProducerDomainRequest request) {
        log.info("Facade: delegando atualizacao de produtor: id={}, userId={}", request.id(), request.userId());
        return updateProducerService.execute(request);
    }

    @Override
    public void deleteProducer(Long id, String userId) {
        log.info("Facade: delegando soft delete de produtor: id={}, userId={}", id, userId);
        deleteProducerService.execute(id, userId);
    }

    @Override
    public Page<Producer> searchProducers(String userId, String query, Pageable pageable) {
        log.info("Facade: delegando busca de produtores: query='{}', userId={}", query, userId);
        return searchProducerService.execute(userId, query, pageable);
    }

    @Override
    public void deactivateProducersByUserId(String userId) {
        log.info("Facade: delegando inativacao em cascata de produtores do usuario: userId={}", userId);
        deactivateProducersByUserIdService.execute(userId);
    }
}
