package com.safralogic.backend.modules.field.application.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.application.event.FieldDeletedEvent;
import com.safralogic.backend.modules.field.application.exception.FieldBusinessException;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldByIdReader;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;

@ExtendWith(MockitoExtension.class)
class DeleteFieldServiceTest {

    @Mock
    private FieldByIdReader findPort;

    @Mock
    private FieldSavePort savePort;

    @Mock
    private FarmFindPort farmFindPort;

    @Mock
    private CycleFindPort cycleFindPort;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private DeleteFieldService service;

    @Test
    void should_deactivateField_when_foundAndFarmActive() {
        Field field = Field.builder().id(1L).farmId(2L).active(true).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(field));
        when(farmFindPort.findById(2L, "user-test")).thenReturn(Optional.of(Farm.builder().id(2L).build()));

        service.execute(1L, "user-test");

        assertFalse(field.isActive());
        verify(farmFindPort).findById(2L, "user-test");
        verify(savePort).save(field);
        verify(eventPublisher).publishEvent(new FieldDeletedEvent(1L, "user-test"));
    }

    @Test
    void should_throwFieldNotFound_when_fieldDoesNotExist() {
        when(findPort.findById(1L)).thenReturn(Optional.empty());

        assertThrows(FieldNotFoundException.class, () -> service.execute(1L, "user-test"));
        verify(farmFindPort, never()).findById(any(), any());
        verify(savePort, never()).save(any());
    }

    @Test
    void should_answerLikeMissingField_when_fieldBelongsToAnotherAccount() {
        Field field = Field.builder().id(1L).farmId(2L).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(field));
        when(farmFindPort.findById(2L, "user-test")).thenReturn(Optional.empty());

        FieldNotFoundException ofOtherAccount = assertThrows(FieldNotFoundException.class, () -> service.execute(1L, "user-test"));
        when(findPort.findById(99L)).thenReturn(Optional.empty());
        FieldNotFoundException missing = assertThrows(FieldNotFoundException.class, () -> service.execute(99L, "user-test"));

        assertEquals(missing.getMessage(), ofOtherAccount.getMessage());
        assertEquals(missing.getHttpStatus(), ofOtherAccount.getHttpStatus());
        verify(savePort, never()).save(any());
    }

    @Test
    void execute_activeCycle_lancaConflito() {
        Field field = Field.builder().id(1L).farmId(2L).active(true).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(field));
        when(farmFindPort.findById(2L, "user-test")).thenReturn(Optional.of(Farm.builder().id(2L).build()));
        when(cycleFindPort.existsActiveByFieldId(1L)).thenReturn(true);

        FieldBusinessException thrown = assertThrows(FieldBusinessException.class, () -> service.execute(1L, "user-test"));

        assertEquals(FieldErrorCode.FIELD_HAS_ACTIVE_CYCLE, thrown.getFieldErrorCode());
        assertEquals(HttpStatus.CONFLICT, thrown.getHttpStatus());
        assertTrue(field.isActive());
        verify(savePort, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void execute_activeCycleButFieldOfAnotherAccount_lancaNaoEncontrado() {
        Field field = Field.builder().id(1L).farmId(2L).active(true).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(field));
        when(farmFindPort.findById(2L, "user-test")).thenReturn(Optional.empty());

        assertThrows(FieldNotFoundException.class, () -> service.execute(1L, "user-test"));

        verify(cycleFindPort, never()).existsActiveByFieldId(any());
        verify(savePort, never()).save(any());
    }
}
