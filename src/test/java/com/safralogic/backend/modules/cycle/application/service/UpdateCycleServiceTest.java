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
import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.dto.UpdateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;

@ExtendWith(MockitoExtension.class)
class UpdateCycleServiceTest {

    @Mock private CycleFindPort findPort;
    @Mock private CycleSavePort savePort;
    @InjectMocks private UpdateCycleService service;

    @Test
    void should_updateName_when_onlyNameProvided() {
        Cycle existing = Cycle.builder().id(1L).name("Old Name").status(CycleStatus.ACTIVE).build();
        UpdateCycleDomainRequest request = new UpdateCycleDomainRequest(1L, "New Name", null, null);

        when(findPort.findById(1L)).thenReturn(Optional.of(existing));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Cycle result = service.execute(request);

        assertThat(result.getName()).isEqualTo("New Name");
        assertThat(result.getStatus()).isEqualTo(CycleStatus.ACTIVE);
        assertThat(result.getEndDate()).isNull();
    }

    @Test
    void should_complete_and_setEndDate_when_statusCompleted() {
        Cycle existing = Cycle.builder().id(1L).status(CycleStatus.ACTIVE).startDate(LocalDate.of(2025, 1, 1)).build();
        UpdateCycleDomainRequest request = new UpdateCycleDomainRequest(1L, null, null, CycleStatus.COMPLETED);

        when(findPort.findById(1L)).thenReturn(Optional.of(existing));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Cycle result = service.execute(request);

        assertThat(result.getStatus()).isEqualTo(CycleStatus.COMPLETED);
        assertThat(result.getEndDate()).isEqualTo(LocalDate.now());
    }

    @Test
    void should_throw_when_cycleNotFound() {
        when(findPort.findById(99L)).thenReturn(Optional.empty());
        UpdateCycleDomainRequest request = new UpdateCycleDomainRequest(99L, null, null, null);
        assertThrows(CycleNotFoundException.class, () -> service.execute(request));
    }

    @Test
    void should_throw_when_cycleAlreadyCompleted() {
        Cycle existing = Cycle.builder().id(1L).status(CycleStatus.COMPLETED).build();
        UpdateCycleDomainRequest request = new UpdateCycleDomainRequest(1L, "New", null, null);

        when(findPort.findById(1L)).thenReturn(Optional.of(existing));

        assertThrows(CycleBusinessException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }
}
