package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.safralogic.backend.modules.operation.application.event.OperationReopenedEvent;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.fixture.ReadOnlyCycleFixture;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.exception.OperationStateException;
import com.safralogic.backend.modules.operation.domain.port.OperationUpdatePort;

@ExtendWith(MockitoExtension.class)
class ReopenOperationServiceTest {

    private static final String DONO = "dono-abc";

    @Mock
    private FindOperationService findOperationService;

    @Mock
    private OperationUpdatePort updatePort;

    @Mock
    private ApplicationEventPublisher events;

    @Mock
    private OperationAccessGuard guard;

    @InjectMocks
    private ReopenOperationService service;

    @Test
    void execute_completedOperation_voltaParaPendenteEGrava() {
        Operation operation = Operation.builder().id(1L).status(OperationStatus.COMPLETED).build();
        when(findOperationService.executeForUpdate(1L, DONO)).thenReturn(operation);
        when(updatePort.update(operation)).thenReturn(operation);

        Operation reaberta = service.execute(1L, DONO);

        assertThat(reaberta.getStatus()).isEqualTo(OperationStatus.PENDING);
        verify(updatePort).update(operation);
        verify(events).publishEvent(new OperationReopenedEvent(1L, DONO));
    }

    @Test
    void execute_operationOfACompletedCycle_staysCompleted_andIsRefusedWith422() {
        Operation operation = Operation.builder().id(1L).cycleId(3L).status(OperationStatus.COMPLETED).build();
        when(findOperationService.executeForUpdate(1L, DONO)).thenReturn(operation);
        doThrow(ReadOnlyCycleFixture.refusal()).when(guard).requireWritableCycle(3L, DONO);

        assertThatThrownBy(() -> service.execute(1L, DONO))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
        assertThat(operation.getStatus()).isEqualTo(OperationStatus.COMPLETED);
        verify(updatePort, never()).update(any());
    }

    @Test
    void execute_completedOperation_keepsTheNotesInTheHistory() {
        Operation operation = Operation.builder().id(1L).status(OperationStatus.COMPLETED)
                .completionNotes("Aplicado em todo o talhão").build();
        when(findOperationService.executeForUpdate(1L, DONO)).thenReturn(operation);
        when(updatePort.update(operation)).thenReturn(operation);

        Operation reaberta = service.execute(1L, DONO);

        assertThat(reaberta.getStatus()).isEqualTo(OperationStatus.PENDING);
        assertThat(reaberta.getCompletionNotes()).isEqualTo("Aplicado em todo o talhão");
    }

    @Test
    void execute_pendingOperation_entityRefusalLeavesWithoutSaving() {
        Operation operation = Operation.builder().id(1L).status(OperationStatus.PENDING).build();
        when(findOperationService.executeForUpdate(1L, DONO)).thenReturn(operation);

        assertThatThrownBy(() -> service.execute(1L, DONO))
                .isInstanceOfSatisfying(OperationStateException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(OperationErrorCode.OPERATION_NOT_COMPLETED);
                    assertThat(e.getOperationId()).isEqualTo(1L);
                });
        verify(updatePort, never()).update(any());
        verify(events, never()).publishEvent(any(Object.class));
    }
}
