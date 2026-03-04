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

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.dto.UpdateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmUpdatePort;
import com.safralogic.backend.modules.farm.fixture.FarmFixture;
import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;

/**
 * Testes unitários para {@link UpdateFarmService}.
 */
@ExtendWith(MockitoExtension.class)
class UpdateFarmServiceTest {

    @Mock
    private FarmFindPort findPort;

    @Mock
    private FarmUpdatePort updatePort;

    @Mock
    private ProducerFindPort producerFindPort;

    @InjectMocks
    private UpdateFarmService updateFarmService;

    @Test
    @DisplayName("Deve atualizar fazenda com sucesso quando existe e produtor está ativo")
    void should_update_farm_when_farm_exists_and_producer_is_active() {
        // Arrange
        UpdateFarmDomainRequest request = FarmFixture.validUpdateDomainRequest();
        Farm farm = FarmFixture.validFarmWithId();
        Producer producer = ProducerFixture.validProducerWithId();
        Farm updatedFarm = Farm.builder()
                .id(1L).name(request.name()).city(request.city()).state(request.state())
                .producerId(1L).active(true).build();

        when(findPort.findById(request.id())).thenReturn(Optional.of(farm));
        when(producerFindPort.findById(farm.getProducerId())).thenReturn(Optional.of(producer));
        when(updatePort.update(any(Farm.class))).thenReturn(updatedFarm);

        // Act
        Farm result = updateFarmService.execute(request);

        // Assert
        assertNotNull(result);
        assertEquals(request.name(), result.getName());
        verify(findPort, times(1)).findById(request.id());
        verify(producerFindPort, times(1)).findById(farm.getProducerId());
        verify(updatePort, times(1)).update(any(Farm.class));
    }

    @Test
    @DisplayName("Deve lançar FarmNotFoundException quando a fazenda não existe")
    void should_throw_farm_not_found_when_farm_does_not_exist() {
        // Arrange
        UpdateFarmDomainRequest request = FarmFixture.validUpdateDomainRequest();
        when(findPort.findById(request.id())).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(FarmNotFoundException.class, () -> updateFarmService.execute(request));
        verify(updatePort, never()).update(any(Farm.class));
    }

    @Test
    @DisplayName("Deve lançar ProducerNotFoundException quando o produtor está inativo")
    void should_throw_producer_not_found_when_producer_is_inactive() {
        // Arrange
        UpdateFarmDomainRequest request = FarmFixture.validUpdateDomainRequest();
        Farm farm = FarmFixture.validFarmWithId();

        when(findPort.findById(request.id())).thenReturn(Optional.of(farm));
        when(producerFindPort.findById(farm.getProducerId())).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ProducerNotFoundException.class, () -> updateFarmService.execute(request));
        verify(updatePort, never()).update(any(Farm.class));
    }
}
