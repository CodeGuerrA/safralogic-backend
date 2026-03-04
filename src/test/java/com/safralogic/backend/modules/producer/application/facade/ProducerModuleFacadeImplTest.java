package com.safralogic.backend.modules.producer.application.facade;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.eq;

import java.util.Collections;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.producer.application.service.UpdateProducerService;
import com.safralogic.backend.modules.producer.application.service.CreateProducerService;
import com.safralogic.backend.modules.producer.application.service.DeleteProducerService;
import com.safralogic.backend.modules.producer.application.service.ListProducerService;
import com.safralogic.backend.modules.producer.application.service.FindProducerService;
import com.safralogic.backend.modules.producer.domain.dto.CreateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.dto.UpdateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;

/**
 * Testes unitários para a implementação da fachada do módulo de Produtores
 * {@link ProducerModuleFacadeImpl}.
 * Esta classe garante que a fachada orquestre corretamente as chamadas para os
 * serviços
 * especializados de aplicação, servindo como o ponto de entrada unificado do
 * módulo.
 */
@ExtendWith(MockitoExtension.class)
class ProducerModuleFacadeImplTest {

    @Mock
    private CreateProducerService createProducerService;
    @Mock
    private FindProducerService findProducerService;
    @Mock
    private ListProducerService listProducerService;
    @Mock
    private UpdateProducerService updateProducerService;
    @Mock
    private DeleteProducerService deleteProducerService;

    @InjectMocks
    private ProducerModuleFacadeImpl facade;

    /**
     * Verifica se a fachada delega corretamente a criação de um produtor para o
     * serviço responsável.
     */
    @Test
    @DisplayName("Deve delegar criacao para o CreateProducerService")
    void should_delegate_create_producer() {
        CreateProducerDomainRequest request = ProducerFixture.validCreateDomainRequest();
        when(createProducerService.execute(any())).thenReturn(ProducerFixture.validProducerWithId());

        Producer result = facade.createProducer(request);

        assertNotNull(result);
        verify(createProducerService, times(1)).execute(request);
    }

    /**
     * Verifica se a fachada delega corretamente a busca de um produtor por ID para
     * o serviço responsável.
     */
    @Test
    @DisplayName("Deve delegar busca para o FindProducerService")
    void should_delegate_find_producer() {
        Long id = 1L;
        when(findProducerService.execute(id)).thenReturn(ProducerFixture.validProducerWithId());

        Producer result = facade.findProducerById(id);

        assertNotNull(result);
        verify(findProducerService, times(1)).execute(id);
    }

    /**
     * Verifica se a fachada delega corretamente a listagem paginada de produtores
     * para o serviço responsável.
     */
    @Test
    @DisplayName("Deve delegar listagem para o ListProducerService")
    void should_delegate_list_producers() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Producer> page = new PageImpl<>(Collections.singletonList(ProducerFixture.validProducerWithId()));
        when(listProducerService.execute(pageable)).thenReturn(page);

        Page<Producer> result = facade.listProducers(pageable);

        assertNotNull(result);
        verify(listProducerService, times(1)).execute(pageable);
    }

    /**
     * Verifica se a fachada delega corretamente a atualização de um produtor para o
     * serviço responsável.
     */
    @Test
    @DisplayName("Deve delegar atualizacao para o UpdateProducerService")
    void should_delegate_update_producer() {
        UpdateProducerDomainRequest request = ProducerFixture.validUpdateDomainRequest();
        when(updateProducerService.execute(any())).thenReturn(ProducerFixture.validProducerWithId());

        Producer result = facade.updateProducer(request);

        assertNotNull(result);
        verify(updateProducerService, times(1)).execute(request);
    }

    /**
     * Verifica se a fachada delega corretamente a exclusão lógica de um produtor
     * para o serviço responsável.
     */
    @Test
    @DisplayName("Deve delegar soft delete para o DeleteProducerService")
    void should_delegate_delete_producer() {
        Long id = 1L;

        facade.deleteProducer(id);

        verify(deleteProducerService, times(1)).execute(id);
    }
}
