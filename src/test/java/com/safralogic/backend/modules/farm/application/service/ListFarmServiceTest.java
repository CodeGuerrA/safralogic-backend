package com.safralogic.backend.modules.farm.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.eq;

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
        Page<Farm> expectedPage = new PageImpl<>(List.of(farm));

        when(producerFindPort.findById(producerId)).thenReturn(Optional.of(producer));
        when(listPort.findAllByProducerId(producerId, pageable)).thenReturn(expectedPage);

        // Act
        Page<Farm> result = listFarmService.execute(producerId, pageable);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        verify(producerFindPort, times(1)).findById(producerId);
        verify(listPort, times(1)).findAllByProducerId(producerId, pageable);
    }

    @Test
    @DisplayName("Deve lançar ProducerNotFoundException quando produtor está inativo")
    void should_throw_producer_not_found_when_producer_is_inactive() {
        // Arrange
        Long producerId = 1L;
        Pageable pageable = PageRequest.of(0, 10);

        when(producerFindPort.findById(producerId)).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ProducerNotFoundException.class, () -> listFarmService.execute(producerId, pageable));
        verify(producerFindPort, times(1)).findById(producerId);
        verify(listPort, never()).findAllByProducerId(any(), any());
    }
}
