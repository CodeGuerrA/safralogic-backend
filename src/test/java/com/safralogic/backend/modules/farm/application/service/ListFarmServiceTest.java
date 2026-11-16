package com.safralogic.backend.modules.farm.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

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

import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmListPort;
import com.safralogic.backend.modules.farm.fixture.FarmFixture;
import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

/**
 * Testes unitários para {@link ListFarmService}.
 */
@ExtendWith(MockitoExtension.class)
class ListFarmServiceTest {

    @Mock
    private FarmListPort listPort;

    @Mock
    private ProducerFindPort producerFindPort;

    @InjectMocks
    private ListFarmService listFarmService;

    @Test
    @DisplayName("Deve listar fazendas quando produtor está ativo")
    void should_list_farms_when_producer_is_active() {
        // Arrange
        Long producerId = 1L;
        Pageable pageable = PageRequest.of(0, 10);
        Producer producer = ProducerFixture.validProducerWithId();
        Farm farm = FarmFixture.validFarmWithId();
        PageResult<Farm> expectedPage = new PageResult<>(List.of(farm), 1);

        when(producerFindPort.findById(producerId, "user-test")).thenReturn(Optional.of(producer));
        when(listPort.listAll(producerId, "user-test", new PageQuery(0, 10, List.of()))).thenReturn(expectedPage);

        // Act
        Page<Farm> result = listFarmService.execute(producerId, "user-test", pageable);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        verify(producerFindPort, times(1)).findById(producerId, "user-test");
        verify(listPort, times(1)).listAll(producerId, "user-test", new PageQuery(0, 10, List.of()));
    }

    @Test
    @DisplayName("Lista todas as fazendas do usuário quando a página é sem limite (estoque pede assim)")
    void should_list_all_farms_when_pageable_is_unpaged() {
        Farm farm = FarmFixture.validFarmWithId();
        when(listPort.listAll(null, "user-test", PageQuery.unpaged(List.of())))
                .thenReturn(new PageResult<>(List.of(farm), 1));

        Page<Farm> result = listFarmService.execute(null, "user-test", Pageable.unpaged());

        assertEquals(List.of(farm), result.getContent());
        verifyNoInteractions(producerFindPort);
    }

    @Test
    @DisplayName("Deve lançar ProducerNotFoundException quando produtor está inativo")
    void should_throw_producer_not_found_when_producer_is_inactive() {
        // Arrange
        Long producerId = 1L;
        Pageable pageable = PageRequest.of(0, 10);

        when(producerFindPort.findById(producerId, "user-test")).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ProducerNotFoundException.class, () -> listFarmService.execute(producerId, "user-test", pageable));
        verify(producerFindPort, times(1)).findById(producerId, "user-test");
        verify(listPort, never()).listAll(any(), any(), any());
    }
}
