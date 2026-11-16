package com.safralogic.backend.modules.farm.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.farm.application.event.FarmDeletedEvent;
import com.safralogic.backend.modules.farm.application.exception.FarmBusinessException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmSavePort;
import com.safralogic.backend.modules.farm.fixture.FarmFixture;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;

/**
 * Testes unitários para {@link DeleteFarmService}.
 */
@ExtendWith(MockitoExtension.class)
class DeleteFarmServiceTest {

    @Mock
    private FarmFindPort findPort;

    @Mock
    private FarmSavePort savePort;

    @Mock
    private ProducerModuleFacade producerModuleFacade;

    @Mock
    private CycleFindPort cycleFindPort;

    @Mock
    private ApplicationEventPublisher eventPublisher;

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

        when(findPort.findById(1L, "user-test")).thenReturn(Optional.of(farm));
        when(savePort.save(any(Farm.class))).thenReturn(deactivatedFarm);

        // Act
        deleteFarmService.execute(1L, "user-test");

        // Assert
        verify(findPort, times(1)).findById(1L, "user-test");
        verify(savePort, times(1)).save(any(Farm.class));
        verify(eventPublisher, times(1)).publishEvent(any(FarmDeletedEvent.class));
        assertFalse(farm.isActive());
    }

    @Test
    @DisplayName("Deve lançar FarmNotFoundException quando fazenda não existe ou está inativa")
    void should_throw_farm_not_found_when_farm_does_not_exist() {
        // Arrange
        when(findPort.findById(99L, "user-test")).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(FarmNotFoundException.class, () -> deleteFarmService.execute(99L, "user-test"));
        verify(savePort, never()).save(any(Farm.class));
    }

    @Test
    void execute_fieldWithActiveCycle_lancaConflito() {
        Farm farm = FarmFixture.validFarmWithId();
        when(findPort.findById(1L, "user-test")).thenReturn(Optional.of(farm));
        when(cycleFindPort.existsActiveByFarmId(1L)).thenReturn(true);

        FarmBusinessException thrown = assertThrows(FarmBusinessException.class,
                () -> deleteFarmService.execute(1L, "user-test"));

        assertEquals(FarmErrorCode.FARM_HAS_ACTIVE_CYCLE, thrown.getFarmErrorCode());
        assertEquals(HttpStatus.CONFLICT, thrown.getHttpStatus());
        assertTrue(farm.isActive());
        verify(savePort, never()).save(any(Farm.class));
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void execute_farmOfAnotherAccountWithActiveCycle_lancaNaoEncontrado() {
        when(findPort.findById(1L, "user-test")).thenReturn(Optional.empty());

        assertThrows(FarmNotFoundException.class, () -> deleteFarmService.execute(1L, "user-test"));

        verify(cycleFindPort, never()).existsActiveByFarmId(any());
    }
}
