package com.safralogic.backend.modules.field.application.service;

import static org.assertj.core.api.Assertions.assertThat;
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

import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldByIdReader;

@ExtendWith(MockitoExtension.class)
class FindFieldServiceTest {

    @Mock
    private FieldByIdReader findPort;

    @Mock
    private FarmFindPort farmFindPort;

    @InjectMocks
    private FindFieldService service;

    @Test
    void should_returnField_when_foundAndFarmActive() {
        Field field = Field.builder().id(1L).farmId(2L).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(field));
        when(farmFindPort.findById(2L, "user-test")).thenReturn(Optional.of(Farm.builder().id(2L).build()));

        Field result = service.execute(1L, "user-test");

        assertThat(result).isEqualTo(field);
        verify(farmFindPort).findById(2L, "user-test");
    }

    @Test
    void should_throwFieldNotFound_when_notFound() {
        when(findPort.findById(1L)).thenReturn(Optional.empty());

        assertThrows(FieldNotFoundException.class, () -> service.execute(1L, "user-test"));
        verify(farmFindPort, never()).findById(any(), any());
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
    }
}
