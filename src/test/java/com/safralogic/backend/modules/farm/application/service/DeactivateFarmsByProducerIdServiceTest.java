package com.safralogic.backend.modules.farm.application.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.safralogic.backend.modules.farm.application.event.FarmDeletedEvent;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmSavePort;

@ExtendWith(MockitoExtension.class)
class DeactivateFarmsByProducerIdServiceTest {

    @Mock
    private FarmFindPort findPort;
    @Mock
    private FarmSavePort savePort;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private DeactivateFarmsByProducerIdService service;

    @Test
    void should_deactivateAllFarmsAndPublishEvents_when_farmsExist() {
        Farm farm1 = Farm.builder().id(1L).active(true).producerId(10L).build();
        Farm farm2 = Farm.builder().id(2L).active(true).producerId(10L).build();
        when(findPort.findByProducerId(10L, "user-test")).thenReturn(List.of(farm1, farm2));

        service.execute(10L, "user-test");

        assertFalse(farm1.isActive());
        assertFalse(farm2.isActive());
        verify(savePort, times(1)).saveAll(anyList());

        ArgumentCaptor<FarmDeletedEvent> captor = ArgumentCaptor.forClass(FarmDeletedEvent.class);
        verify(eventPublisher, times(2)).publishEvent(captor.capture());
        List<FarmDeletedEvent> events = captor.getAllValues();
        assertTrue(events.stream().anyMatch(e -> e.farmId().equals(1L) && e.userId().equals("user-test")));
        assertTrue(events.stream().anyMatch(e -> e.farmId().equals(2L) && e.userId().equals("user-test")));
    }

    @Test
    void should_doNothing_when_noFarmsFound() {
        when(findPort.findByProducerId(99L, "user-test")).thenReturn(List.of());

        service.execute(99L, "user-test");

        verify(savePort, never()).saveAll(anyList());
        verify(savePort, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }
}
