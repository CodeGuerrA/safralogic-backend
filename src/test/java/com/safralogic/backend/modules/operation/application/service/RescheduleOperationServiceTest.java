package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.fixture.ReadOnlyCycleFixture;
import com.safralogic.backend.modules.operation.application.exception.OperationNotFoundException;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.exception.OperationStateException;
import com.safralogic.backend.modules.operation.domain.port.OperationFindPort;
import com.safralogic.backend.modules.operation.domain.port.OperationUpdatePort;

@ExtendWith(MockitoExtension.class)
class RescheduleOperationServiceTest {

    @Mock
    private OperationFindPort findPort;
    @Mock
    private OperationUpdatePort updatePort;
    @Mock
    private OperationAccessGuard guard;
    @Mock
    private PlantingProofRecorder proofRecorder;

    private RescheduleOperationService service;

    @BeforeEach
    void setUp() {
        service = new RescheduleOperationService(new FindOperationService(findPort), updatePort, guard, proofRecorder);
    }

    @Test
    void should_AnswerNotFound404_when_OperationDoesNotExistOrBelongsToAnotherUser() {
        when(findPort.findByIdAndUserIdForUpdate(9L, "user-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.execute("user-1", 9L, LocalDate.now(), LocalTime.NOON))
                .isInstanceOfSatisfying(OperationNotFoundException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(updatePort, never()).update(any());
    }

    @Test
    void execute_operationOfACompletedCycle_isRefusedWith422BeforeAnyChange() {
        Operation pending = Operation.builder().id(9L).cycleId(4L).status(OperationStatus.PENDING)
                .date(LocalDate.of(2026, 1, 1)).build();
        when(findPort.findByIdAndUserIdForUpdate(9L, "user-1")).thenReturn(Optional.of(pending));
        doThrow(ReadOnlyCycleFixture.refusal()).when(guard).requireWritableCycle(4L, "user-1");

        assertThatThrownBy(() -> service.execute("user-1", 9L, LocalDate.now(), LocalTime.NOON))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
        assertThat(pending.getDate()).isEqualTo(LocalDate.of(2026, 1, 1));
        verify(updatePort, never()).update(any());
    }

    @Test
    void execute_completedOperation_entityRefusalLeavesWithoutSaving() {
        Operation completed = Operation.builder().id(9L).status(OperationStatus.COMPLETED).build();
        when(findPort.findByIdAndUserIdForUpdate(9L, "user-1")).thenReturn(Optional.of(completed));

        assertThatThrownBy(() -> service.execute("user-1", 9L, LocalDate.now(), LocalTime.NOON))
                .isInstanceOfSatisfying(OperationStateException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(OperationErrorCode.OPERATION_ALREADY_COMPLETED);
                    assertThat(e.getOperationId()).isEqualTo(9L);
                });
        verify(updatePort, never()).update(any());
    }
}
