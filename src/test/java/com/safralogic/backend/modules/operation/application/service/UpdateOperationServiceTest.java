package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.fixture.ReadOnlyCycleFixture;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldByIdReader;
import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.domain.exception.OperationStateException;
import com.safralogic.backend.modules.operation.domain.port.OperationUpdatePort;

@ExtendWith(MockitoExtension.class)
class UpdateOperationServiceTest {

    @Mock
    private FindOperationService findOperationService;
    @Mock
    private OperationUpdatePort updatePort;
    @Mock
    private FieldByIdReader fieldFindPort;
    @Mock
    private OperationAccessGuard guard;

    @Mock
    private PlantingProofRecorder proofRecorder;

    /** A transação em si é do Spring; aqui o template só executa o callback. */
    @Spy
    private TransactionTemplate transactionTemplate = new TransactionTemplate(mock(PlatformTransactionManager.class));

    @InjectMocks
    private UpdateOperationService service;

    @Test
    void should_RefuseWith422_when_TheOperationBelongsToACompletedCycle() {
        Operation existing = Operation.builder().id(7L).fieldId(1L).cycleId(10L).build();
        when(findOperationService.execute(7L, "user-1")).thenReturn(existing);
        when(findOperationService.executeForUpdate(7L, "user-1")).thenReturn(existing);
        doThrow(ReadOnlyCycleFixture.refusal()).when(guard).requireWritableCycle(10L, "user-1");
        UpdateOperationDomainRequest request = new UpdateOperationDomainRequest(
                7L, 1L, 10L, OperationType.PLANTING, LocalDate.now(), LocalTime.of(8, 0),
                BigDecimal.ONE, null, null, null, null, null, null, null, null, "user-1", null, false);

        assertThatThrownBy(() -> service.execute(request))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
        verifyNoInteractions(fieldFindPort);
        verify(updatePort, never()).update(any());
    }

    @Test
    void should_AnswerFieldNotFound_when_FieldWasRemovedBeforeTheUpdateArrived() {
        when(findOperationService.execute(7L, "user-1")).thenReturn(Operation.builder().id(7L).fieldId(1L).build());
        when(findOperationService.executeForUpdate(7L, "user-1")).thenReturn(Operation.builder().id(7L).fieldId(1L).build());
        when(fieldFindPort.findById(1L)).thenReturn(Optional.empty());
        UpdateOperationDomainRequest request = new UpdateOperationDomainRequest(
                7L, 1L, 10L, OperationType.PLANTING, LocalDate.now(), LocalTime.of(8, 0),
                BigDecimal.ONE, null, null, null, null, null, null, null, null, "user-1", null, false);

        assertThatThrownBy(() -> service.execute(request)).isInstanceOf(FieldNotFoundException.class);
        verify(updatePort, never()).update(any());
    }

    @Test
    void should_RefuseAreaAboveTheFieldArea_when_UpdateAsks999HaInA120Point5HaField() {
        Operation existing = Operation.builder().id(7L).fieldId(1L).build();
        when(findOperationService.execute(7L, "user-1")).thenReturn(existing);
        when(findOperationService.executeForUpdate(7L, "user-1")).thenReturn(existing);
        when(fieldFindPort.findById(1L))
                .thenReturn(Optional.of(Field.builder().id(1L).identification("Gleba A")
                        .area(new BigDecimal("120.5")).build()));
        UpdateOperationDomainRequest request = new UpdateOperationDomainRequest(
                7L, 1L, 10L, OperationType.PLANTING, LocalDate.now(), LocalTime.of(8, 0),
                new BigDecimal("999"), null, null, null, null, null, null, null, null, "user-1", null, false);

        assertThatThrownBy(() -> service.execute(request))
                .isInstanceOfSatisfying(OperationBusinessException.class, e -> {
                    assertThat(e.getOperationErrorCode()).isEqualTo(OperationErrorCode.OPERATION_INVALID_AREA);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                });
        verify(updatePort, never()).update(any());
    }

    @Test
    void should_CheckTheAreaAgainstTheOperationsOwnField_when_RequestCarriesAnotherFieldId() {
        Operation existing = Operation.builder().id(7L).fieldId(1L).build();
        when(findOperationService.execute(7L, "user-1")).thenReturn(existing);
        when(findOperationService.executeForUpdate(7L, "user-1")).thenReturn(existing);
        when(fieldFindPort.findById(1L))
                .thenReturn(Optional.of(Field.builder().id(1L).identification("Gleba A")
                        .area(new BigDecimal("120.5")).build()));
        UpdateOperationDomainRequest request = new UpdateOperationDomainRequest(
                7L, 2L, null, OperationType.PLANTING, LocalDate.now(), LocalTime.of(8, 0),
                new BigDecimal("999"), null, null, null, null, null, null, null, null, "user-1", null, false);

        assertThatThrownBy(() -> service.execute(request))
                .isInstanceOfSatisfying(OperationBusinessException.class,
                        e -> assertThat(e.getOperationErrorCode())
                                .isEqualTo(OperationErrorCode.OPERATION_INVALID_AREA));
        verify(fieldFindPort, never()).findById(2L);
    }

    @Test
    void execute_completedOperation_entityRefusalLeavesWithoutSaving() {
        Operation completed = Operation.builder().id(7L).fieldId(1L).status(OperationStatus.COMPLETED).build();
        when(findOperationService.execute(7L, "user-1")).thenReturn(completed);
        when(findOperationService.executeForUpdate(7L, "user-1")).thenReturn(completed);
        when(fieldFindPort.findById(1L))
                .thenReturn(Optional.of(Field.builder().id(1L).identification("Gleba A")
                        .area(new BigDecimal("120.5")).build()));
        UpdateOperationDomainRequest request = new UpdateOperationDomainRequest(
                7L, 1L, 10L, OperationType.PLANTING, LocalDate.now(), LocalTime.of(8, 0),
                BigDecimal.ONE, null, null, null, null, null, null, null, null, "user-1", null, false);

        assertThatThrownBy(() -> service.execute(request))
                .isInstanceOfSatisfying(OperationStateException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(OperationErrorCode.OPERATION_ALREADY_COMPLETED);
                    assertThat(e.getOperationId()).isEqualTo(7L);
                });
        verify(updatePort, never()).update(any());
    }

    @Test
    void execute_planting_evaluatesTheZarcBeforeTheLockAndAppliesTheProofInsideIt() {
        Operation existing = Operation.builder().id(7L).fieldId(1L).type(OperationType.PLANTING).build();
        LocalDate date = LocalDate.of(2026, 10, 15);
        PlantingProofRecorder.PreparedProof proof = new PlantingProofRecorder.PreparedProof(1L,
                OperationType.PLANTING, date, null);
        when(findOperationService.execute(7L, "user-1")).thenReturn(existing);
        when(findOperationService.executeForUpdate(7L, "user-1")).thenReturn(existing);
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).area(BigDecimal.TEN).build()));
        when(proofRecorder.prepare(1L, OperationType.PLANTING, date, "user-1")).thenReturn(proof);
        when(updatePort.update(existing)).thenReturn(existing);

        service.execute(new UpdateOperationDomainRequest(7L, 1L, 10L, OperationType.PLANTING, date,
                LocalTime.of(8, 0), BigDecimal.ONE, null, null, null, null, null, null, null, null, "user-1", null,
                false));

        org.mockito.InOrder order = org.mockito.Mockito.inOrder(proofRecorder, findOperationService);
        order.verify(proofRecorder).prepare(1L, OperationType.PLANTING, date, "user-1");
        order.verify(findOperationService).executeForUpdate(7L, "user-1");
        order.verify(proofRecorder).apply(existing, proof);
    }

    @Test
    void execute_operationOfAnotherAccount_isNotFoundAndTheZarcIsNeverEvaluated() {
        when(findOperationService.execute(7L, "user-2"))
                .thenThrow(new com.safralogic.backend.modules.operation.application.exception.OperationNotFoundException(
                        OperationErrorCode.OPERATION_NOT_FOUND, "Operação não encontrada", 7L));

        assertThatThrownBy(() -> service.execute(new UpdateOperationDomainRequest(7L, 1L, 10L,
                OperationType.PLANTING, LocalDate.now(), LocalTime.of(8, 0), BigDecimal.ONE, null, null, null, null,
                null, null, null, null, "user-2", null, false)))
                .isInstanceOf(com.safralogic.backend.modules.operation.application.exception.OperationNotFoundException.class);
        verifyNoInteractions(proofRecorder);
        verify(findOperationService, never()).executeForUpdate(any(), any());
    }
}
