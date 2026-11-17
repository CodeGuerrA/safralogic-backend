package com.safralogic.backend.modules.field.application.service;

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

import com.safralogic.backend.modules.field.application.event.FieldDeletedEvent;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldsByFarmReader;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;

@ExtendWith(MockitoExtension.class)
class DeactivateFieldsByFarmIdServiceTest {

    @Mock
    private FieldsByFarmReader findPort;
    @Mock
    private FieldSavePort savePort;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private DeactivateFieldsByFarmIdService service;

    @Test
    void should_deactivateAllFieldsAndPublishEvents_when_fieldsExist() {
        Field field1 = Field.builder().id(1L).active(true).farmId(5L).build();
        Field field2 = Field.builder().id(2L).active(true).farmId(5L).build();
        when(findPort.findByFarmId(5L)).thenReturn(List.of(field1, field2));

        service.execute(5L, "user-test");

        assertFalse(field1.isActive());
        assertFalse(field2.isActive());
        verify(savePort, times(1)).saveAll(anyList());

        ArgumentCaptor<FieldDeletedEvent> captor = ArgumentCaptor.forClass(FieldDeletedEvent.class);
        verify(eventPublisher, times(2)).publishEvent(captor.capture());
        List<FieldDeletedEvent> events = captor.getAllValues();
        assertTrue(events.stream().anyMatch(e -> e.fieldId().equals(1L) && e.userId().equals("user-test")));
        assertTrue(events.stream().anyMatch(e -> e.fieldId().equals(2L) && e.userId().equals("user-test")));
    }

    @Test
    void should_doNothing_when_noFieldsFound() {
        when(findPort.findByFarmId(99L)).thenReturn(List.of());

        service.execute(99L, "user-test");

        verify(savePort, never()).saveAll(anyList());
        verify(savePort, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }
}
