package com.safralogic.backend.modules.producer.application.facade;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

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

import com.safralogic.backend.modules.producer.application.service.*;
import com.safralogic.backend.modules.producer.domain.dto.request.CreateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.dto.request.UpdateProducerDomainRequest;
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
        String userId = "user-test";
        when(findProducerService.execute(id, userId)).thenReturn(ProducerFixture.validProducerWithId());

        Producer result = facade.findProducerById(id, userId);

        assertNotNull(result);
        verify(findProducerService, times(1)).execute(id, userId);
    }

    @Test
    @DisplayName("Deve delegar a busca com contagem de fazendas para o caminho que responde")
    void should_delegate_find_producer_with_farm_count() {
        when(findProducerService.executeWithFarmCount(1L, "user-test")).thenReturn(ProducerFixture.validProducerWithId());

        assertNotNull(facade.findProducerWithFarmCount(1L, "user-test"));
        verify(findProducerService, times(1)).executeWithFarmCount(1L, "user-test");
        verify(findProducerService, never()).execute(any(), any());
    }

    /**
     * Verifica se a fachada delega corretamente a listagem paginada de produtores
     * para o serviço responsável.
     */
    @Test
    @DisplayName("Deve delegar listagem para o ListProducerService")
    void should_delegate_list_producers() {
        String userId = "user-test";
        Pageable pageable = PageRequest.of(0, 10);
        Page<Producer> page = new PageImpl<>(Collections.singletonList(ProducerFixture.validProducerWithId()));
        when(listProducerService.execute(userId, pageable)).thenReturn(page);

        Page<Producer> result = facade.listProducers(userId, pageable);

        assertNotNull(result);
        verify(listProducerService, times(1)).execute(userId, pageable);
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
        String userId = "user-test";

        facade.deleteProducer(id, userId);

        verify(deleteProducerService, times(1)).execute(id, userId);
    }
}
