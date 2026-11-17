package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.safralogic.backend.modules.operation.application.event.OperationCompletedEvent;
import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.fixture.ReadOnlyCycleFixture;
import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.exception.OperationStateException;
import com.safralogic.backend.modules.operation.domain.port.OperationUpdatePort;

@ExtendWith(MockitoExtension.class)
class FinalizeOperationServiceTest {

    private static final String DONO = "dono-abc";

    @Mock
    private FindOperationService findOperationService;

    @Mock
    private OperationUpdatePort updatePort;

    @Mock
    private ApplicationEventPublisher events;

    @Mock
    private OperationAccessGuard guard;

    @Mock
    private PlantingProofRecorder proofRecorder;

    /** A transação em si é do Spring; aqui o template só executa o callback. */
    @Spy
    private TransactionTemplate transactionTemplate = new TransactionTemplate(mock(PlatformTransactionManager.class));

    @InjectMocks
    private FinalizeOperationService service;

    @Test
    void execute_withNotes_finalizesAndStoresTheTrimmedNotes() {
        Operation operation = Operation.builder().id(1L).status(OperationStatus.PENDING).build();
        when(findOperationService.execute(1L, DONO)).thenReturn(operation);
        when(findOperationService.executeForUpdate(1L, DONO)).thenReturn(operation);
        when(updatePort.update(operation)).thenReturn(operation);

        Operation finalized = service.execute(1L, DONO, "  Aplicado 2 L/ha em todo o talhão.  ");

        assertThat(finalized.getStatus()).isEqualTo(OperationStatus.COMPLETED);
        assertThat(finalized.getCompletionNotes()).isEqualTo("Aplicado 2 L/ha em todo o talhão.");
        verify(updatePort).update(operation);
    }

    @Test
    void execute_completing_announcesItToWhoListens() {
        Operation operation = Operation.builder().id(1L).fieldId(7L).cycleId(5L).date(LocalDate.of(2026, 11, 3))
                .status(OperationStatus.PENDING).build();
        when(findOperationService.execute(1L, DONO)).thenReturn(operation);
        when(findOperationService.executeForUpdate(1L, DONO)).thenReturn(operation);
        when(updatePort.update(operation)).thenReturn(operation);

        service.execute(1L, DONO, "Feito");

        verify(events).publishEvent(new OperationCompletedEvent(1L, 7L, 5L, LocalDate.of(2026, 11, 3), DONO));
    }

    @Test
    void execute_pendingOperationOfACompletedCycle_isRefusedWith422WithoutSaving() {
        Operation operation = Operation.builder().id(1L).cycleId(3L).status(OperationStatus.PENDING).build();
        when(findOperationService.execute(1L, DONO)).thenReturn(operation);
        when(findOperationService.executeForUpdate(1L, DONO)).thenReturn(operation);
        doThrow(ReadOnlyCycleFixture.refusal()).when(guard).requireWritableCycle(3L, DONO);

        assertThatThrownBy(() -> service.execute(1L, DONO, "Aplicado em todo o talhão"))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
        verify(updatePort, never()).update(any());
    }

    /** Reenvio do app offline de uma finalização que já valeu: não grava nada, então segue devolvendo a operação. */
    @Test
    void execute_repeatedFinalizationInACompletedCycle_writesNothingAndStillAnswers() {
        Operation operation = Operation.builder().id(1L).cycleId(3L).status(OperationStatus.COMPLETED)
                .completionNotes("Aplicado em todo o talhão").build();
        when(findOperationService.execute(1L, DONO)).thenReturn(operation);
        when(findOperationService.executeForUpdate(1L, DONO)).thenReturn(operation);

        Operation answered = service.execute(1L, DONO, "Aplicado em todo o talhão");

        assertThat(answered).isSameAs(operation);
        verify(updatePort, never()).update(any());
    }

    @Test
    void execute_blankNotes_refusesWithoutSaving() {
        Operation operation = Operation.builder().id(1L).status(OperationStatus.PENDING).build();
        when(findOperationService.execute(1L, DONO)).thenReturn(operation);
        when(findOperationService.executeForUpdate(1L, DONO)).thenReturn(operation);

        assertThatThrownBy(() -> service.execute(1L, DONO, "   "))
                .isInstanceOfSatisfying(OperationStateException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(OperationErrorCode.OPERATION_COMPLETION_NOTES_REQUIRED));
        assertThat(operation.getStatus()).isEqualTo(OperationStatus.PENDING);
        verify(updatePort, never()).update(any());
    }

    @Test
    void execute_refinalizingAReopenedOperation_replacesThePreviousNotes() {
        Operation operation = Operation.builder().id(1L).status(OperationStatus.PENDING)
                .completionNotes("Relato antigo").build();
        when(findOperationService.execute(1L, DONO)).thenReturn(operation);
        when(findOperationService.executeForUpdate(1L, DONO)).thenReturn(operation);
        when(updatePort.update(operation)).thenReturn(operation);

        Operation finalized = service.execute(1L, DONO, "Relato corrigido");

        assertThat(finalized.getCompletionNotes()).isEqualTo("Relato corrigido");
    }

    @Test
    void execute_withoutNotes_finalizesWithoutNotes_forTheOldMobileApp() {
        Operation operation = Operation.builder().id(1L).status(OperationStatus.PENDING).build();
        when(findOperationService.execute(1L, DONO)).thenReturn(operation);
        when(findOperationService.executeForUpdate(1L, DONO)).thenReturn(operation);
        when(updatePort.update(operation)).thenReturn(operation);

        Operation finalized = service.execute(1L, DONO, null);

        assertThat(finalized.getStatus()).isEqualTo(OperationStatus.COMPLETED);
        assertThat(finalized.getCompletionNotes()).isNull();
        verify(updatePort).update(operation);
    }

    @Test
    void execute_alreadyCompletedWithoutNotes_returnsTheSameWithoutSaving() {
        // Retentativa do app: a resposta se perdeu e ele reenvia.
        Operation operation = Operation.builder().id(1L).status(OperationStatus.COMPLETED)
                .completionNotes("Relato original").build();
        when(findOperationService.execute(1L, DONO)).thenReturn(operation);
        when(findOperationService.executeForUpdate(1L, DONO)).thenReturn(operation);

        Operation result = service.execute(1L, DONO, null);

        assertThat(result.getCompletionNotes()).isEqualTo("Relato original");
        verify(updatePort, never()).update(any());
        // A retentativa não pode baixar o estoque duas vezes.
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void execute_alreadyCompletedWithTheSameNotes_returnsTheSameWithoutSaving() {
        Operation operation = Operation.builder().id(1L).status(OperationStatus.COMPLETED)
                .completionNotes("Relato original").build();
        when(findOperationService.execute(1L, DONO)).thenReturn(operation);
        when(findOperationService.executeForUpdate(1L, DONO)).thenReturn(operation);

        Operation result = service.execute(1L, DONO, "  Relato original ");

        assertThat(result.getCompletionNotes()).isEqualTo("Relato original");
        verify(updatePort, never()).update(any());
        // A retentativa não pode baixar o estoque duas vezes.
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void execute_alreadyCompletedWithDifferentNotes_refusesWithConflictAndKeepsTheNotes() {
        Operation operation = Operation.builder().id(1L).status(OperationStatus.COMPLETED)
                .completionNotes("Relato original").build();
        when(findOperationService.execute(1L, DONO)).thenReturn(operation);
        when(findOperationService.executeForUpdate(1L, DONO)).thenReturn(operation);

        assertThatThrownBy(() -> service.execute(1L, DONO, "Outro relato"))
                .isInstanceOfSatisfying(OperationBusinessException.class, e -> {
                    assertThat(e.getOperationErrorCode()).isEqualTo(OperationErrorCode.OPERATION_COMPLETION_NOTES_CONFLICT);
                    assertThat(e.getHttpStatus()).isEqualTo(org.springframework.http.HttpStatus.CONFLICT);
                });
        assertThat(operation.getCompletionNotes()).isEqualTo("Relato original");
        verify(updatePort, never()).update(any());
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void execute_pendingPlanting_evaluatesTheZarcBeforeTheLockAndAppliesTheProofInsideIt() {
        LocalDate date = LocalDate.of(2026, 11, 3);
        Operation operation = Operation.builder().id(1L).fieldId(7L).cycleId(5L).date(date)
                .type(com.safralogic.backend.modules.operation.domain.enums.OperationType.PLANTING)
                .status(OperationStatus.PENDING).build();
        PlantingProofRecorder.PreparedProof proof = new PlantingProofRecorder.PreparedProof(7L,
                operation.getType(), date, null);
        when(findOperationService.execute(1L, DONO)).thenReturn(operation);
        when(findOperationService.executeForUpdate(1L, DONO)).thenReturn(operation);
        when(proofRecorder.prepare(7L, operation.getType(), date, DONO)).thenReturn(proof);
        when(updatePort.update(operation)).thenReturn(operation);

        service.execute(1L, DONO, "Feito");

        org.mockito.InOrder order = org.mockito.Mockito.inOrder(proofRecorder, findOperationService);
        order.verify(proofRecorder).prepare(7L, operation.getType(), date, DONO);
        order.verify(findOperationService).executeForUpdate(1L, DONO);
        order.verify(proofRecorder).apply(operation, proof);
    }

    @Test
    void execute_alreadyCompleted_doesNotSpendAZarcEvaluation() {
        Operation operation = Operation.builder().id(1L).status(OperationStatus.COMPLETED)
                .completionNotes("Relato original").build();
        when(findOperationService.execute(1L, DONO)).thenReturn(operation);
        when(findOperationService.executeForUpdate(1L, DONO)).thenReturn(operation);

        service.execute(1L, DONO, "Relato original");

        verify(proofRecorder, never()).prepare(any(), any(), any(), any());
    }
}
