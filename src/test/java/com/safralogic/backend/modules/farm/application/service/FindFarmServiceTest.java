package com.safralogic.backend.modules.farm.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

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

        when(findPort.findById(1L, "user-test")).thenReturn(Optional.of(farm));
        when(producerFindPort.findById(farm.getProducerId(), "user-test")).thenReturn(Optional.of(producer));

        // Act
        Farm result = findFarmService.execute(1L, "user-test");

        // Assert
        assertNotNull(result);
        assertEquals(farm.getId(), result.getId());
        verify(findPort, times(1)).findById(1L, "user-test");
        verify(producerFindPort, times(1)).findById(farm.getProducerId(), "user-test");
    }

    @Test
    @DisplayName("Deve lançar FarmNotFoundException quando a fazenda não existe ou está inativa")
    void should_throw_farm_not_found_when_farm_is_inactive() {
        // Arrange
        when(findPort.findById(99L, "user-test")).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(FarmNotFoundException.class, () -> findFarmService.execute(99L, "user-test"));
        verify(findPort, times(1)).findById(99L, "user-test");
        verify(producerFindPort, never()).findById(any(), any());
    }

    @Test
    @DisplayName("Deve lançar ProducerNotFoundException quando o produtor está inativo")
    void should_throw_producer_not_found_when_producer_is_inactive() {
        // Arrange
        Farm farm = FarmFixture.validFarmWithId();

        when(findPort.findById(1L, "user-test")).thenReturn(Optional.of(farm));
        when(producerFindPort.findById(farm.getProducerId(), "user-test")).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ProducerNotFoundException.class, () -> findFarmService.execute(1L, "user-test"));
        verify(findPort, times(1)).findById(1L, "user-test");
        verify(producerFindPort, times(1)).findById(farm.getProducerId(), "user-test");
    }

    @Test
    @DisplayName("Deve buscar com a contagem de talhões só no caminho que responde, e sem ela no que apenas confere")
    void should_ask_for_field_count_only_on_the_response_path() {
        Farm farm = FarmFixture.validFarmWithId();
        when(findPort.findByIdWithFieldCount(1L, "user-test")).thenReturn(Optional.of(farm));
        when(producerFindPort.findById(farm.getProducerId(), "user-test"))
                .thenReturn(Optional.of(ProducerFixture.validProducerWithId()));

        Farm result = findFarmService.executeWithFieldCount(1L, "user-test");

        assertSame(farm, result);
        verify(findPort, never()).findById(any(), any());
    }

    @Test
    @DisplayName("Deve lançar FarmNotFoundException na busca com contagem quando a fazenda não existe")
    void should_throw_farm_not_found_on_count_path_too() {
        when(findPort.findByIdWithFieldCount(99L, "user-test")).thenReturn(Optional.empty());

        assertThrows(FarmNotFoundException.class, () -> findFarmService.executeWithFieldCount(99L, "user-test"));
        verify(producerFindPort, never()).findById(any(), any());
    }
}
