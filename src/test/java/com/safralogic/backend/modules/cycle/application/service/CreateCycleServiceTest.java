package com.safralogic.backend.modules.cycle.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;

@ExtendWith(MockitoExtension.class)
class CreateCycleServiceTest {

    @Mock private CycleSavePort savePort;
    @Mock private CycleFindPort findPort;
    @Mock private FieldFindPort fieldFindPort;

    @InjectMocks
    private CreateCycleService service;

    @Test
    void should_createCycle_with_generatedName_when_fieldHasCropAndNoActiveCycle() {
        Field field = Field.builder().id(1L).currentCrop("Soja").build();
        CreateCycleDomainRequest request = new CreateCycleDomainRequest(1L, LocalDate.of(2025, 10, 1));

        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));
        when(findPort.findActiveByFieldId(1L)).thenReturn(Optional.empty());
        when(savePort.save(any(Cycle.class))).thenAnswer(inv -> inv.getArgument(0));

        Cycle result = service.execute(request);

        assertThat(result.getName()).isEqualTo("Safra Soja 2025/26");
        assertThat(result.getCulture()).isEqualTo("Soja");
        assertThat(result.getStatus()).isEqualTo(CycleStatus.ACTIVE);
        verify(savePort).save(any(Cycle.class));
    }

    @Test
    void should_generateName_correctly_for_first_semester() {
        Field field = Field.builder().id(1L).currentCrop("Milho").build();
        CreateCycleDomainRequest request = new CreateCycleDomainRequest(1L, LocalDate.of(2026, 2, 15));

        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));
        when(findPort.findActiveByFieldId(1L)).thenReturn(Optional.empty());
        when(savePort.save(any(Cycle.class))).thenAnswer(inv -> inv.getArgument(0));

        Cycle result = service.execute(request);

        assertThat(result.getName()).isEqualTo("Safra Milho 2025/26");
    }

    @Test
    void should_throw_when_fieldNotFound() {
        CreateCycleDomainRequest request = new CreateCycleDomainRequest(99L, LocalDate.now());
        when(fieldFindPort.findById(99L)).thenReturn(Optional.empty());

        assertThrows(FieldNotFoundException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_throw_when_fieldHasNoCrop() {
        Field field = Field.builder().id(1L).currentCrop(null).build();
        CreateCycleDomainRequest request = new CreateCycleDomainRequest(1L, LocalDate.now());
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));

        assertThrows(CycleBusinessException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_throw_when_activeAlreadyExists() {
        Field field = Field.builder().id(1L).currentCrop("Milho").build();
        CreateCycleDomainRequest request = new CreateCycleDomainRequest(1L, LocalDate.now());
        Cycle existing = Cycle.builder().id(5L).status(CycleStatus.ACTIVE).build();

        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));
        when(findPort.findActiveByFieldId(1L)).thenReturn(Optional.of(existing));

        assertThrows(CycleBusinessException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }
}
