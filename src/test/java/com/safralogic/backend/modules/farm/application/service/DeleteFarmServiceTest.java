package com.safralogic.backend.modules.farm.application.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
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
import com.safralogic.backend.modules.farm.domain.port.FarmSavePort;
import com.safralogic.backend.modules.farm.fixture.FarmFixture;

/**
 * Testes unitários para {@link DeleteFarmService}.
 */
@ExtendWith(MockitoExtension.class)
class DeleteFarmServiceTest {

    @Mock
    private FarmFindPort findPort;

    @Mock
    private FarmSavePort savePort;

    @InjectMocks
    private DeleteFarmService deleteFarmService;

    @Test
    @DisplayName("Deve desativar fazenda com sucesso (soft delete)")
    void should_deactivate_farm_when_farm_exists() {
        // Arrange
        Farm farm = FarmFixture.validFarmWithId();
        Farm deactivatedFarm = Farm.builder()
                .id(1L).name(farm.getName()).city(farm.getCity()).state(farm.getState())
                .producerId(farm.getProducerId()).active(false).build();

        when(findPort.findById(1L)).thenReturn(Optional.of(farm));
        when(savePort.save(any(Farm.class))).thenReturn(deactivatedFarm);

        // Act
        deleteFarmService.execute(1L);

        // Assert
        verify(findPort, times(1)).findById(1L);
        verify(savePort, times(1)).save(any(Farm.class));
        assertFalse(farm.isActive());
    }

    @Test
    @DisplayName("Deve lançar FarmNotFoundException quando fazenda não existe ou está inativa")
    void should_throw_farm_not_found_when_farm_does_not_exist() {
        // Arrange
        when(findPort.findById(99L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(FarmNotFoundException.class, () -> deleteFarmService.execute(99L));
        verify(savePort, never()).save(any(Farm.class));
    }
}
