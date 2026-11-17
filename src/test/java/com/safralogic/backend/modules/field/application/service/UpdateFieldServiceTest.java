package com.safralogic.backend.modules.field.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.dto.request.UpdateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldByIdReader;
import com.safralogic.backend.modules.field.domain.port.FieldUpdatePort;

@ExtendWith(MockitoExtension.class)
class UpdateFieldServiceTest {

    @Mock
    private FieldUpdatePort updatePort;

    @Mock
    private FieldByIdReader findPort;

    @Mock
    private FarmFindPort farmFindPort;

    @InjectMocks
    private UpdateFieldService service;

    @Test
    void should_updateField_when_foundAndFarmActive() {
        UpdateFieldDomainRequest request = new UpdateFieldDomainRequest(
                1L, "Gleba B", new BigDecimal("200.0"), "Milho", "Arenoso", "user-test");

        Field existingField = Field.builder().id(1L).farmId(2L).identification("Gleba A").build();
        when(findPort.findById(1L)).thenReturn(Optional.of(existingField));
        when(farmFindPort.findById(2L, "user-test")).thenReturn(Optional.of(Farm.builder().id(2L).build()));
        when(updatePort.update(any(Field.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Field result = service.execute(request);

        assertThat(result.getIdentification()).isEqualTo("Gleba B");
        verify(farmFindPort).findById(2L, "user-test");
        verify(updatePort).update(existingField);
    }

    @Test
    void should_throwFieldNotFound_when_fieldDoesNotExist() {
        UpdateFieldDomainRequest request = new UpdateFieldDomainRequest(
                1L, "Gleba B", new BigDecimal("200.0"), "Milho", "Arenoso", "user-test");

        when(findPort.findById(1L)).thenReturn(Optional.empty());

        assertThrows(FieldNotFoundException.class, () -> service.execute(request));
        verify(farmFindPort, never()).findById(any(), any());
        verify(updatePort, never()).update(any());
    }

    @Test
    void should_answerLikeMissingField_when_fieldBelongsToAnotherAccount() {
        UpdateFieldDomainRequest request = new UpdateFieldDomainRequest(
                1L, "Gleba B", new BigDecimal("200.0"), "Milho", "Arenoso", "user-test");

        Field existingField = Field.builder().id(1L).farmId(2L).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(existingField));
        when(farmFindPort.findById(2L, "user-test")).thenReturn(Optional.empty());

        FieldNotFoundException ofOtherAccount = assertThrows(FieldNotFoundException.class, () -> service.execute(request));
        when(findPort.findById(99L)).thenReturn(Optional.empty());
        UpdateFieldDomainRequest missingRequest = new UpdateFieldDomainRequest(
                99L, "Gleba B", new BigDecimal("200.0"), "Milho", "Arenoso", "user-test");
        FieldNotFoundException missing = assertThrows(FieldNotFoundException.class,
                () -> service.execute(missingRequest));

        assertEquals(missing.getMessage(), ofOtherAccount.getMessage());
        assertEquals(missing.getHttpStatus(), ofOtherAccount.getHttpStatus());
        verify(updatePort, never()).update(any());
    }
}
