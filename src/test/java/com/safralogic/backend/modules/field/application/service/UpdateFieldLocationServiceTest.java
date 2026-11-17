package com.safralogic.backend.modules.field.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.dto.request.UpdateFieldLocationDomainRequest;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldByIdReader;
import com.safralogic.backend.modules.field.domain.port.FieldUpdatePort;

@ExtendWith(MockitoExtension.class)
class UpdateFieldLocationServiceTest {

    @Mock
    private FieldByIdReader findPort;
    @Mock
    private FieldUpdatePort updatePort;
    @Mock
    private FarmFindPort farmFindPort;

    @InjectMocks
    private UpdateFieldLocationService service;

    @Test
    void should_saveLocation_when_fieldBelongsToUser() {
        Field field = Field.builder().id(1L).farmId(2L).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(field));
        when(farmFindPort.findById(2L, "user-a")).thenReturn(Optional.of(Farm.builder().id(2L).build()));
        when(updatePort.update(any(Field.class))).thenAnswer(call -> call.getArgument(0));

        Field saved = service.execute(new UpdateFieldLocationDomainRequest(1L, -13.45, -56.08, "user-a"));

        assertThat(saved.getLatitude()).isEqualTo(-13.45);
        assertThat(saved.getLongitude()).isEqualTo(-56.08);
    }

    @Test
    void should_answerNotFound_when_fieldBelongsToAnotherAccount() {
        Field field = Field.builder().id(1L).farmId(2L).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(field));
        when(farmFindPort.findById(2L, "user-b")).thenReturn(Optional.empty());

        assertThrows(FieldNotFoundException.class,
                () -> service.execute(new UpdateFieldLocationDomainRequest(1L, -13.45, -56.08, "user-b")));
        verify(updatePort, never()).update(any());
    }

    @Test
    void should_rejectOutOfRangeCoordinate() {
        Field field = Field.builder().id(1L).farmId(2L).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(field));
        when(farmFindPort.findById(2L, "user-a")).thenReturn(Optional.of(Farm.builder().id(2L).build()));

        assertThrows(IllegalArgumentException.class,
                () -> service.execute(new UpdateFieldLocationDomainRequest(1L, 91.0, -56.08, "user-a")));
        verify(updatePort, never()).update(any());
    }
}
