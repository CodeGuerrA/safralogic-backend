package com.safralogic.backend.modules.producer.application.facade;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.application.service.FindAllProducerDetailsService;
import com.safralogic.backend.modules.producer.application.service.FindProducerService;
import com.safralogic.backend.modules.producer.application.service.ListProducerService;
import com.safralogic.backend.modules.producer.application.service.SearchProducerService;
import com.safralogic.backend.modules.producer.domain.dto.response.ProducerResponseDetails;
import com.safralogic.backend.modules.producer.domain.entity.Producer;

import lombok.RequiredArgsConstructor;

/**
 * Consultas de produtor para quem lê de fora do módulo (hoje, o assistente). Só lê: a gravação fica na
 * {@link ProducerModuleFacade}. Cada cliente recebe só o papel que usa ({@link ProducerNameLookup},
 * {@link ProducerReader}, {@link ProducerDetailsLister}); a fachada compõe os três sobre os services que já existem.
 */
@Component
@RequiredArgsConstructor
public class ProducerQueryFacade implements ProducerNameLookup, ProducerReader, ProducerDetailsLister {

    private final SearchProducerService searchProducerService;
    private final FindAllProducerDetailsService findAllProducerDetailsService;
    private final ListProducerService listProducerService;
    private final FindProducerService findProducerService;

    @Override
    public List<Producer> findProducersByName(String userId, String name) {
        return searchProducerService.execute(userId, name);
    }

    @Override
    public List<Producer> listProducers(String userId, int max) {
        return listProducerService.execute(userId, PageRequest.of(0, max)).getContent();
    }

    @Override
    public Producer findProducerById(Long id, String userId) {
        return findProducerService.execute(id, userId);
    }

    @Override
    public List<ProducerResponseDetails> listProducerDetails(String userId) {
        return findAllProducerDetailsService.execute(userId);
    }
}
