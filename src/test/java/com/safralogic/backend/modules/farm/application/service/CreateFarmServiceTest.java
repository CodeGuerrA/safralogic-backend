package com.safralogic.backend.modules.farm.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.eq;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.domain.dto.CreateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmSavePort;
import com.safralogic.backend.modules.farm.fixture.FarmFixture;
import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;

/**
 * Testes unitários para {@link CreateFarmService}.
 */
@ExtendWith(MockitoExtension.class)
class CreateFarmServiceTest {

    @Mock
    private FarmSavePort savePort;

    @Mock
    private ProducerFindPort producerFindPort;

    @InjectMocks
    private CreateFarmService createFarmService;

    @Test
    @DisplayName("Deve criar fazenda com sucesso quando produtor está ativo")
    void should_create_farm_when_producer_is_active() {
        // Arrange
        CreateFarmDomainRequest request = FarmFixture.validCreateDomainRequest();
        Producer producer = ProducerFixture.validProducerWithId();
        Farm expectedFarm = FarmFixture.validFarmWithId();

        when(producerFindPort.findById(request.producerId())).thenReturn(Optional.of(producer));
        when(savePort.save(any(Farm.class))).thenReturn(expectedFarm);

        // Act
        Farm result = createFarmService.execute(request);

        // Assert
        assertNotNull(result);
        assertEquals(expectedFarm.getName(), result.getName());
        assertEquals(expectedFarm.getProducerId(), result.getProducerId());
        assertTrue(result.isActive());

        verify(producerFindPort, times(1)).findById(request.producerId());
        verify(savePort, times(1)).save(any(Farm.class));
    }

    @Test
    @DisplayName("Deve lançar ProducerNotFoundException quando produtor está inativo ou não existe")
    void should_throw_producer_not_found_when_producer_is_inactive() {
        // Arrange
        CreateFarmDomainRequest request = FarmFixture.validCreateDomainRequest();

        when(producerFindPort.findById(request.producerId())).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ProducerNotFoundException.class, () -> createFarmService.execute(request));

        verify(producerFindPort, times(1)).findById(request.producerId());
        verify(savePort, never()).save(any(Farm.class));
    }
}
