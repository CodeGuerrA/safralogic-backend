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

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.fixture.FarmFixture;
import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;

/**
 * Testes unitários para {@link FindFarmService}.
 */
@ExtendWith(MockitoExtension.class)
class FindFarmServiceTest {

    @Mock
    private FarmFindPort findPort;

    @Mock
    private ProducerFindPort producerFindPort;

    @InjectMocks
    private FindFarmService findFarmService;

    @Test
    @DisplayName("Deve retornar fazenda quando ela existe e o produtor está ativo")
    void should_return_farm_when_farm_exists_and_producer_is_active() {
        // Arrange
        Farm farm = FarmFixture.validFarmWithId();
        Producer producer = ProducerFixture.validProducerWithId();

        when(findPort.findById(1L)).thenReturn(Optional.of(farm));
        when(producerFindPort.findById(farm.getProducerId())).thenReturn(Optional.of(producer));

        // Act
        Farm result = findFarmService.execute(1L);

        // Assert
        assertNotNull(result);
        assertEquals(farm.getId(), result.getId());
        verify(findPort, times(1)).findById(1L);
        verify(producerFindPort, times(1)).findById(farm.getProducerId());
    }

    @Test
    @DisplayName("Deve lançar FarmNotFoundException quando a fazenda não existe ou está inativa")
    void should_throw_farm_not_found_when_farm_is_inactive() {
        // Arrange
        when(findPort.findById(99L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(FarmNotFoundException.class, () -> findFarmService.execute(99L));
        verify(findPort, times(1)).findById(99L);
        verify(producerFindPort, never()).findById(any());
    }

    @Test
    @DisplayName("Deve lançar ProducerNotFoundException quando o produtor está inativo")
    void should_throw_producer_not_found_when_producer_is_inactive() {
        // Arrange
        Farm farm = FarmFixture.validFarmWithId();

        when(findPort.findById(1L)).thenReturn(Optional.of(farm));
        when(producerFindPort.findById(farm.getProducerId())).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ProducerNotFoundException.class, () -> findFarmService.execute(1L));
        verify(findPort, times(1)).findById(1L);
        verify(producerFindPort, times(1)).findById(farm.getProducerId());
    }
}
