package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.ActiveCycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleByIdFindPort;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.domain.port.OperationFindPort;
import com.safralogic.backend.modules.operation.domain.port.OperationSavePort;
import com.safralogic.backend.modules.operation.domain.port.OperationUpdatePort;
import com.safralogic.backend.modules.zarc.application.facade.PlantingEvaluator;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingEvaluationStatus;

/**
 * A prova do ZARC no plantio com o recorder de verdade (só o ZARC é simulado): criar, mudar a data, remarcar e
 * finalizar gravam o retrato da data da vez; plantio com o ZARC fora do ar grava do mesmo jeito; outro tipo não
 * chama o ZARC.
 */
class OperationZarcProofFlowTest {

    private static final LocalDate IN = LocalDate.of(2026, 10, 15);
    private static final LocalDate OUT = LocalDate.of(2026, 11, 25);
    private static final String USER = "user-a";

    private final PlantingEvaluator evaluator = mock(PlantingEvaluator.class);
    private final PlantingProofRecorder recorder = new PlantingProofRecorder(evaluator,
            java.time.Clock.fixed(java.time.Instant.parse("2026-11-17T15:00:00Z"), java.time.ZoneId.of("America/Sao_Paulo")));
    private final OperationFindPort findPort = mock(OperationFindPort.class);
    private final OperationUpdatePort updatePort = mock(OperationUpdatePort.class);
    private final OperationAccessGuard guard = mock(OperationAccessGuard.class);
    private final org.springframework.transaction.support.TransactionTemplate tx =
            new org.springframework.transaction.support.TransactionTemplate(
                    mock(org.springframework.transaction.PlatformTransactionManager.class));

    @BeforeEach
    void echoUpdates() {
        when(updatePort.update(any(Operation.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(evaluator.evaluate(anyLong(), anyString(), any(LocalDate.class))).thenAnswer(invocation -> {
            LocalDate date = invocation.getArgument(2);
            boolean in = date.equals(IN);
            return new PlantingEvaluation(in ? PlantingEvaluationStatus.IN_WINDOW : PlantingEvaluationStatus.OUT_OF_WINDOW,
                    date, in ? 29 : 33, in ? 30 : 0, "Port.398_de_11-11-2026", "2026/2027", 20, "SEQUEIRO", 1, false, null);
        });
    }

    private Operation pending(OperationType type, LocalDate date) {
        Operation operation = Operation.builder().id(1L).fieldId(7L).cycleId(5L).type(type).date(date)
                .time(LocalTime.of(8, 0)).status(OperationStatus.PENDING).build();
        when(findPort.findByIdAndUserId(1L, USER)).thenReturn(Optional.of(operation));
        when(findPort.findByIdAndUserIdForUpdate(1L, USER)).thenReturn(Optional.of(operation));
        return operation;
    }

    @Test
    @DisplayName("Criar plantio grava o retrato da data; criar outro tipo não chama o ZARC")
    void create_plantingEOutroTipo_carimbaSoOPlanting() {
        OperationSavePort savePort = mock(OperationSavePort.class);
        FieldFindPort fieldFindPort = mock(FieldFindPort.class);
        ActiveCycleFindPort activeCycle = mock(ActiveCycleFindPort.class);
        CycleByIdFindPort cycleById = mock(CycleByIdFindPort.class);
        when(savePort.save(any(Operation.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(fieldFindPort.findById(7L)).thenReturn(Optional.of(Field.builder().id(7L).area(new BigDecimal("100")).build()));
        when(cycleById.findById(5L)).thenReturn(Optional.of(Cycle.builder().id(5L).fieldId(7L).build()));
        CreateOperationService service = new CreateOperationService(savePort, mock(OperationFindPort.class),
                fieldFindPort, new OperationCycleSelector(activeCycle, cycleById), recorder);

        Operation planting = service.execute(new CreateOperationDomainRequest(7L, 5L, OperationType.PLANTING, OUT,
                LocalTime.of(8, 0), BigDecimal.TEN, null, null, null, null, null, null, null, null, USER)).operation();

        assertThat(planting.getZarcProof().status()).isEqualTo("OUT_OF_WINDOW");
        assertThat(planting.getZarcProof().decendio()).isEqualTo(33);

        org.mockito.Mockito.clearInvocations(evaluator);
        Operation spraying = service.execute(new CreateOperationDomainRequest(7L, 5L, OperationType.SPRAYING, OUT,
                LocalTime.of(8, 0), BigDecimal.TEN, null, null, null, null, null, null, null, null, USER)).operation();

        assertThat(spraying.getZarcProof()).isNull();
        verifyNoInteractions(evaluator);
    }

    @Test
    @DisplayName("Falha do ZARC não impede criar o plantio: grava sem retrato")
    void create_zarcFails_gravaAOperationMesmoAssim() {
        OperationSavePort savePort = mock(OperationSavePort.class);
        FieldFindPort fieldFindPort = mock(FieldFindPort.class);
        CycleByIdFindPort cycleById = mock(CycleByIdFindPort.class);
        when(savePort.save(any(Operation.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(fieldFindPort.findById(7L)).thenReturn(Optional.of(Field.builder().id(7L).area(new BigDecimal("100")).build()));
        when(cycleById.findById(5L)).thenReturn(Optional.of(Cycle.builder().id(5L).fieldId(7L).build()));
        when(evaluator.evaluate(anyLong(), anyString(), any(LocalDate.class)))
                .thenThrow(new IllegalStateException("tábua fora do ar"));
        CreateOperationService service = new CreateOperationService(savePort, mock(OperationFindPort.class),
                fieldFindPort, new OperationCycleSelector(mock(ActiveCycleFindPort.class), cycleById), recorder);

        Operation planting = service.execute(new CreateOperationDomainRequest(7L, 5L, OperationType.PLANTING, IN,
                LocalTime.of(8, 0), BigDecimal.TEN, null, null, null, null, null, null, null, null, USER)).operation();

        assertThat(planting.getId()).isNull();
        assertThat(planting.getDate()).isEqualTo(IN);
        assertThat(planting.getZarcProof()).isNull();
    }

    @Test
    @DisplayName("Remarcar o plantio troca o retrato pela avaliação da nova data (a última vale)")
    void reschedule_newDate_substituiOProof() {
        pending(OperationType.PLANTING, IN);
        RescheduleOperationService service = new RescheduleOperationService(new FindOperationService(findPort),
                updatePort, guard, recorder, tx);

        Operation first = service.execute(USER, 1L, IN, LocalTime.of(8, 0));
        assertThat(first.getZarcProof().status()).isEqualTo("IN_WINDOW");

        Operation moved = service.execute(USER, 1L, OUT, LocalTime.of(8, 0));
        assertThat(moved.getZarcProof().status()).isEqualTo("OUT_OF_WINDOW");
        assertThat(moved.getZarcProof().decendio()).isEqualTo(33);
    }

    @Test
    @DisplayName("Remarcar com o ZARC fora do ar grava a nova data sem retrato, e não deixa o retrato da data antiga")
    void reschedule_zarcFails_gravaSemProof() {
        Operation operation = pending(OperationType.PLANTING, IN);
        RescheduleOperationService service = new RescheduleOperationService(new FindOperationService(findPort),
                updatePort, guard, recorder, tx);
        service.execute(USER, 1L, IN, LocalTime.of(8, 0));
        when(evaluator.evaluate(anyLong(), anyString(), any(LocalDate.class))).thenThrow(new IllegalStateException("fora do ar"));

        Operation moved = service.execute(USER, 1L, OUT, LocalTime.of(9, 0));

        assertThat(moved).isSameAs(operation);
        assertThat(moved.getDate()).isEqualTo(OUT);
        assertThat(moved.getZarcProof()).isNull();
    }

    @Test
    @DisplayName("Mudar a data pela edição grava o retrato; trocar o tipo para outro some com ele")
    void update_mudaDateOuTipo_gravaOuRemoveOProof() {
        Operation operation = pending(OperationType.PLANTING, IN);
        FindOperationService find = new FindOperationService(findPort);
        FieldFindPort fieldFindPort = mock(FieldFindPort.class);
        when(fieldFindPort.findById(7L)).thenReturn(Optional.of(Field.builder().id(7L).area(new BigDecimal("100")).build()));
        UpdateOperationService service = new UpdateOperationService(find, updatePort, fieldFindPort, guard, recorder, tx);

        Operation edited = service.execute(new UpdateOperationDomainRequest(1L, 7L, 5L, OperationType.PLANTING, OUT,
                LocalTime.of(8, 0), BigDecimal.TEN, null, null, null, null, null, null, null, null, USER, null, false));
        assertThat(edited.getZarcProof().status()).isEqualTo("OUT_OF_WINDOW");

        Operation retyped = service.execute(new UpdateOperationDomainRequest(1L, 7L, 5L, OperationType.SPRAYING, OUT,
                LocalTime.of(8, 0), BigDecimal.TEN, null, null, null, null, null, null, null, null, USER, null, false));
        assertThat(retyped).isSameAs(operation);
        assertThat(retyped.getZarcProof()).isNull();
    }

    @Test
    @DisplayName("Finalizar o plantio grava o retrato da data de quando foi feito")
    void finalize_planting_gravaOProofDaDate() {
        pending(OperationType.PLANTING, OUT);
        FinalizeOperationService service = new FinalizeOperationService(new FindOperationService(findPort), updatePort,
                mock(ApplicationEventPublisher.class), guard, recorder, tx);

        Operation finalized = service.execute(1L, USER, "Plantado em todo o talhão");

        assertThat(finalized.getStatus()).isEqualTo(OperationStatus.COMPLETED);
        assertThat(finalized.getZarcProof().status()).isEqualTo("OUT_OF_WINDOW");
    }

    @Test
    @DisplayName("Finalizar outro tipo de operação não chama o ZARC")
    void finalize_otherType_naoChamaOZarc() {
        pending(OperationType.FERTILIZING, OUT);
        FinalizeOperationService service = new FinalizeOperationService(new FindOperationService(findPort), updatePort,
                mock(ApplicationEventPublisher.class), guard, recorder, tx);

        service.execute(1L, USER, "Adubado");

        verifyNoInteractions(evaluator);
    }
}
