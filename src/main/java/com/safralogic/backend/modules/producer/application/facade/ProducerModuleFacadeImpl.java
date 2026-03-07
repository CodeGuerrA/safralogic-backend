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

    @Override
    public Producer createProducer(CreateProducerDomainRequest request) {
        log.info("Facade: delegando criacao de produtor");
        return createProducerService.execute(request);
    }

    @Override
    public Producer findProducerById(Long id) {
        log.info("Facade: delegando busca de produtor: id={}", id);
        return findProducerService.execute(id);
    }

    @Override
    public Page<Producer> listProducers(Pageable pageable) {
        log.info("Facade: delegando listagem de produtores");
        return listProducerService.execute(pageable);
    }

    @Override
    public Producer updateProducer(UpdateProducerDomainRequest request) {
        log.info("Facade: delegando atualizacao de produtor: id={}", request.id());
        return updateProducerService.execute(request);
    }

    @Override
    public void deleteProducer(Long id) {
        log.info("Facade: delegando soft delete de produtor: id={}", id);
        deleteProducerService.execute(id);
    }

    @Override
    public Page<Producer> searchProducers(String query, Pageable pageable) {
        log.info("Facade: delegando busca de produtores: query='{}'", query);
        return searchProducerService.execute(query, pageable);
    }
}
