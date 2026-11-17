package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.fixture.ReadOnlyCycleFixture;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationByOwnerReader;
import com.safralogic.backend.modules.operation.domain.port.OperationRestorePort;

@ExtendWith(MockitoExtension.class)
class RestoreOperationServiceTest {

    private static final String DONO = "dono-abc";

    @Mock private OperationByOwnerReader findPort;
    @Mock private OperationRestorePort restorePort;
    @Mock private OperationAccessGuard guard;

    @InjectMocks private RestoreOperationService service;

    @Test
    void execute_deletedOperationOfAnActiveCycle_comesBack() {
        Operation restored = Operation.builder().id(1L).cycleId(3L).build();
        when(findPort.findByIdAndUserId(1L, DONO)).thenReturn(Optional.empty());
        when(restorePort.restore(1L, DONO)).thenReturn(Optional.of(restored));

        assertThat(service.execute(1L, DONO)).isSameAs(restored);
        verify(guard).requireWritableCycle(3L, DONO);
    }

    @Test
    void execute_deletedOperationOfACompletedCycle_isRefusedWith422() {
        Operation restored = Operation.builder().id(1L).cycleId(3L).build();
        when(findPort.findByIdAndUserId(1L, DONO)).thenReturn(Optional.empty());
        when(restorePort.restore(1L, DONO)).thenReturn(Optional.of(restored));
        doThrow(ReadOnlyCycleFixture.refusal()).when(guard).requireWritableCycle(3L, DONO);

        assertThatThrownBy(() -> service.execute(1L, DONO))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
    }

    /** A restauração e a conferência da safra são uma transação só: a recusa desfaz o que a restauração gravou. */
    @Test
    void execute_runsInOneTransaction_soTheRefusalUndoesTheRestore() throws NoSuchMethodException {
        assertThat(RestoreOperationService.class.getMethod("execute", Long.class, String.class)
                .isAnnotationPresent(Transactional.class)).isTrue();
    }

    @Test
    void execute_operationThatIsAlreadyActive_writesNothingSoItNeedsNoCycleCheck() {
        Operation active = Operation.builder().id(1L).cycleId(3L).build();
        when(findPort.findByIdAndUserId(1L, DONO)).thenReturn(Optional.of(active));

        assertThat(service.execute(1L, DONO)).isSameAs(active);
        verifyNoInteractions(restorePort, guard);
    }
}
