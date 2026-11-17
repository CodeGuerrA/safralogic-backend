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
import com.safralogic.backend.modules.cycle.domain.dto.CompleteCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;
import com.safralogic.backend.modules.operation.domain.port.CyclePendingOperationsChecker;
import com.safralogic.backend.modules.visit.domain.port.CycleOpenVisitsChecker;
import com.safralogic.backend.shared.util.BrazilDateTime;

@ExtendWith(MockitoExtension.class)
class CompleteCycleServiceTest {

    @Mock private CycleFindPort findPort;
    @Mock private CycleSavePort savePort;
    @Mock private CycleOpenVisitsChecker openVisitsChecker;
    @Mock private CyclePendingOperationsChecker pendingOperationsChecker;
    @InjectMocks private CompleteCycleService service;

    @Test
    void should_completeCycle_when_active() {
        Cycle existing = Cycle.builder().id(1L).status(CycleStatus.ACTIVE)
                .startDate(LocalDate.of(2025, 10, 1)).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(existing));
        when(openVisitsChecker.existsOpenByCycleId(1L)).thenReturn(false);
        when(pendingOperationsChecker.existsPendingByCycleId(1L)).thenReturn(false);
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Cycle result = service.execute(new CompleteCycleDomainRequest(1L));

        assertThat(result.getStatus()).isEqualTo(CycleStatus.COMPLETED);
        assertThat(result.getEndDate()).isEqualTo(BrazilDateTime.nowDate());
        verify(savePort).save(existing);
    }

    @Test
    void should_throw_when_cycleNotFound() {
        when(findPort.findById(99L)).thenReturn(Optional.empty());
        CompleteCycleDomainRequest request = new CompleteCycleDomainRequest(99L);
        assertThrows(CycleNotFoundException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_throw_when_alreadyCompleted() {
        Cycle existing = Cycle.builder().id(1L).status(CycleStatus.COMPLETED).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(existing));
        CompleteCycleDomainRequest request = new CompleteCycleDomainRequest(1L);
        assertThrows(CycleBusinessException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_refuse_andNotSave_when_cycleHasOpenVisits() {
        Cycle existing = Cycle.builder().id(1L).status(CycleStatus.ACTIVE).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(existing));
        when(openVisitsChecker.existsOpenByCycleId(1L)).thenReturn(true);

        CycleBusinessException error = assertThrows(CycleBusinessException.class,
                () -> service.execute(new CompleteCycleDomainRequest(1L)));

        assertThat(error.getCycleErrorCode()).isEqualTo(CycleErrorCode.CYCLE_HAS_OPEN_VISITS);
        assertThat(existing.getStatus()).isEqualTo(CycleStatus.ACTIVE);
        verify(savePort, never()).save(any());
    }

    @Test
    void should_refuse_andNotSave_when_cycleHasPendingOperations() {
        Cycle existing = Cycle.builder().id(1L).status(CycleStatus.ACTIVE).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(existing));
        when(openVisitsChecker.existsOpenByCycleId(1L)).thenReturn(false);
        when(pendingOperationsChecker.existsPendingByCycleId(1L)).thenReturn(true);

        CycleBusinessException error = assertThrows(CycleBusinessException.class,
                () -> service.execute(new CompleteCycleDomainRequest(1L)));

        assertThat(error.getCycleErrorCode()).isEqualTo(CycleErrorCode.CYCLE_HAS_PENDING_OPERATIONS);
        assertThat(existing.getStatus()).isEqualTo(CycleStatus.ACTIVE);
        verify(savePort, never()).save(any());
    }
}
