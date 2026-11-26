package com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.ai.application.exception.PendingActionNotFoundException;
import com.safralogic.backend.modules.ai.application.port.FlowCloser;
import com.safralogic.backend.modules.ai.application.service.PendingActionFixtures;
import com.safralogic.backend.modules.ai.domain.enums.ActionStatus;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.FinalizeOperationToolRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.OperationCostToolRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.OperationsWithoutCostToolResult;
import com.safralogic.backend.modules.cycle.application.facade.ActiveCycleLookup;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.field.application.facade.OwnedFieldFinder;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.application.exception.OperationNotFoundException;
import com.safralogic.backend.modules.operation.application.facade.OperationAssistantAccess;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

/**
 * Concluir operação e lançar custo pelo chat: só propõem; gravam no Confirmar, com o dono do contexto, e o
 * Desfazer devolve o estado anterior sem passar por cima do que a pessoa fez em outra tela.
 */
class OperationCompletionToolsTest {

    private static final String USER = "kc-dono";

    private final List<String> events = new ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };
    private final OperationAssistantAccess operations = mock(OperationAssistantAccess.class);
    private final OwnedFieldFinder fieldFinder = mock(OwnedFieldFinder.class);
    private final FieldNameResolver resolver = mock(FieldNameResolver.class);
    private final ActiveCycleLookup cycles = mock(ActiveCycleLookup.class);
    private final FlowCloser flows = mock(FlowCloser.class);
    private final PendingActionFixtures.Setup actions = PendingActionFixtures.setup();
    private final OperationCompletionTools completion = new OperationCompletionTools(bus, operations, fieldFinder,
            actions.service, flows);
    private final OperationCostTools cost = new OperationCostTools(bus, operations, fieldFinder, actions.service);
    private final OperationCostLookupTools lookup = new OperationCostLookupTools(bus, operations, resolver, cycles);
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));

    /** A operação guardada: relida a cada leitura e trocada por cada gravação, como o banco. */
    private final AtomicReference<Operation> stored = new AtomicReference<>();

    @BeforeEach
    void thePersistedOperation() {
        stored.set(operation(OperationStatus.PENDING, null, null));
        lenient().when(operations.findOperationById(7L, USER)).thenAnswer(call -> stored.get());
        lenient().when(operations.finalizeOperation(eq(7L), eq(USER), anyString())).thenAnswer(call -> {
            stored.set(operation(OperationStatus.COMPLETED, call.getArgument(2), stored.get().getCost()));
            return stored.get();
        });
        lenient().when(operations.reopenOperation(7L, USER)).thenAnswer(call -> {
            stored.set(operation(OperationStatus.PENDING, stored.get().getCompletionNotes(), stored.get().getCost()));
            return stored.get();
        });
        lenient().when(operations.updateCost(eq(7L), any(), eq(USER))).thenAnswer(call -> {
            Operation current = stored.get();
            stored.set(operation(current.getStatus(), current.getCompletionNotes(), call.getArgument(1)));
            return stored.get();
        });
        lenient().when(fieldFinder.findFieldById(3L, USER))
                .thenReturn(Field.builder().id(3L).identification("Talhão Norte").build());
    }

    private static Operation operation(OperationStatus status, String notes, BigDecimal cost) {
        return Operation.builder().id(7L).fieldId(3L).cycleId(5L).type(OperationType.SPRAYING).status(status)
                .date(LocalDate.of(2026, 11, 25)).time(LocalTime.of(7, 0)).completionNotes(notes).cost(cost).build();
    }

    // ---------- concluir ----------

    @Test
    void finalize_onlyProposes_andTheConfirmWritesWithTheUserFromTheContext() {
        String reply = completion.finalizeOperation(new FinalizeOperationToolRequest(7L, "Aplicado 2 L/ha, sem vento"), context);

        verify(operations, never()).finalizeOperation(any(), any(), any());
        assertThat(reply).contains("NADA foi gravado");
        assertThat(actions.store.last().type()).isEqualTo(ActionType.UPDATE);
        assertThat(actions.store.last().summaryLines()).contains("Operação: Pulverização no talhão Talhão Norte",
                "Situação: Pendente → Concluída", "O que foi feito: Aplicado 2 L/ha, sem vento");
        verify(flows).clearFlow(USER);

        actions.service.confirm(actions.store.last().id(), USER);

        verify(operations).finalizeOperation(7L, USER, "Aplicado 2 L/ha, sem vento");
        assertThat(stored.get().getStatus()).isEqualTo(OperationStatus.COMPLETED);
    }

    @Test
    void finalize_withoutTheReport_asksForItAndProposesNothing() {
        for (String blank : new String[] { null, "  " }) {
            String reply = completion.finalizeOperation(new FinalizeOperationToolRequest(7L, blank), context);

            assertThat(reply).contains("o que foi feito");
        }
        verifyNoInteractions(operations);
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void finalize_reportOver2000Characters_isRefused() {
        String reply = completion.finalizeOperation(new FinalizeOperationToolRequest(7L, "x".repeat(2001)), context);

        assertThat(reply).contains("2000");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void finalize_alreadyCompleted_proposesNothing() {
        stored.set(operation(OperationStatus.COMPLETED, "feito", null));

        String reply = completion.finalizeOperation(new FinalizeOperationToolRequest(7L, "outro relato"), context);

        assertThat(reply).contains("já está concluída");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void finalize_undoReopensTheOperation() {
        completion.finalizeOperation(new FinalizeOperationToolRequest(7L, "Aplicado"), context);
        var saved = actions.service.confirm(actions.store.last().id(), USER);

        var undone = actions.service.undo(saved.undoActionId(), USER);

        assertThat(undone.status()).isEqualTo(ActionStatus.UNDONE);
        verify(operations).reopenOperation(7L, USER);
        assertThat(stored.get().getStatus()).isEqualTo(OperationStatus.PENDING);
    }

    @Test
    void finalize_undoAfterTheOperationWasReopenedAndFinalizedAgainWithAnotherReport_failsAndWritesNothing() {
        completion.finalizeOperation(new FinalizeOperationToolRequest(7L, "Aplicado"), context);
        var saved = actions.service.confirm(actions.store.last().id(), USER);
        stored.set(operation(OperationStatus.COMPLETED, "Relato corrigido em outra tela", null));

        var undone = actions.service.undo(saved.undoActionId(), USER);

        assertThat(undone.status()).isEqualTo(ActionStatus.FAILED);
        verify(operations, never()).reopenOperation(any(), any());
    }

    @Test
    void finalize_anotherUsersOperation_isNotFound_noProposalAndNoWrite() {
        when(operations.findOperationById(7L, USER)).thenThrow(new OperationNotFoundException(
                OperationErrorCode.OPERATION_NOT_FOUND, "Operação não encontrada", 7L));

        String reply = completion.finalizeOperation(new FinalizeOperationToolRequest(7L, "Aplicado"), context);

        assertThat(reply).contains("Operação não encontrada");
        assertThat(actions.store.all()).isEmpty();
        verify(operations, never()).finalizeOperation(any(), any(), any());
    }

    @Test
    void finalize_theProposalOfOneUserCannotBeConfirmedByAnother() {
        completion.finalizeOperation(new FinalizeOperationToolRequest(7L, "Aplicado"), context);

        assertThatThrownBy(() -> actions.service.confirm(actions.store.last().id(), "kc-outro"))
                .isInstanceOf(PendingActionNotFoundException.class);
        verify(operations, never()).finalizeOperation(any(), any(), any());
    }

    @Test
    void finalize_withoutUserInTheContext_doesNotCallTheFacade() {
        ToolContext withoutUser = new ToolContext(Map.of("requestId", "req-1"));

        assertThatThrownBy(() -> completion.finalizeOperation(new FinalizeOperationToolRequest(7L, "x"), withoutUser))
                .isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(operations);
    }

    // ---------- custo ----------

    @Test
    void cost_onlyProposes_andTheConfirmWritesTheCost() {
        String reply = cost.registerOperationCost(new OperationCostToolRequest(7L, new BigDecimal("1533.95")), context);

        verify(operations, never()).updateCost(any(), any(), any());
        assertThat(reply).contains("NADA foi gravado");
        assertThat(actions.store.last().type()).isEqualTo(ActionType.UPDATE);
        assertThat(actions.store.last().summaryLines()).contains("Operação: Pulverização no talhão Talhão Norte",
                "Custo (R$): (vazio) → 1.533,95");

        actions.service.confirm(actions.store.last().id(), USER);

        verify(operations).updateCost(7L, new BigDecimal("1533.95"), USER);
    }

    @Test
    void cost_undoPutsThePreviousCostBack_includingNoCost() {
        cost.registerOperationCost(new OperationCostToolRequest(7L, new BigDecimal("800")), context);
        var saved = actions.service.confirm(actions.store.last().id(), USER);

        actions.service.undo(saved.undoActionId(), USER);

        verify(operations).updateCost(7L, null, USER);
        assertThat(stored.get().getCost()).isNull();
    }

    @Test
    void cost_undoAfterTheCostChangedElsewhere_failsAndWritesNothing() {
        cost.registerOperationCost(new OperationCostToolRequest(7L, new BigDecimal("800")), context);
        var saved = actions.service.confirm(actions.store.last().id(), USER);
        stored.set(operation(OperationStatus.PENDING, null, new BigDecimal("999")));

        var undone = actions.service.undo(saved.undoActionId(), USER);

        assertThat(undone.status()).isEqualTo(ActionStatus.FAILED);
        verify(operations).updateCost(7L, new BigDecimal("800"), USER);
        verify(operations, never()).updateCost(7L, null, USER);
    }

    @Test
    void cost_sameAsCurrent_proposesNothing() {
        stored.set(operation(OperationStatus.PENDING, null, new BigDecimal("800.00")));

        String reply = cost.registerOperationCost(new OperationCostToolRequest(7L, new BigDecimal("800")), context);

        assertThat(reply).contains("Nada para alterar");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void cost_invalidValues_areRefusedBeforeProposing() {
        for (BigDecimal bad : new BigDecimal[] { null, new BigDecimal("-1"), new BigDecimal("10.123"),
                new BigDecimal("12345678901") }) {
            String reply = cost.registerOperationCost(new OperationCostToolRequest(7L, bad), context);

            assertThat(reply).contains("custo");
        }
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void cost_anotherUsersOperation_isNotFound_noProposalAndNoWrite() {
        when(operations.findOperationById(7L, USER)).thenThrow(new OperationNotFoundException(
                OperationErrorCode.OPERATION_NOT_FOUND, "Operação não encontrada", 7L));

        String reply = cost.registerOperationCost(new OperationCostToolRequest(7L, BigDecimal.TEN), context);

        assertThat(reply).contains("Operação não encontrada");
        assertThat(actions.store.all()).isEmpty();
        verify(operations, never()).updateCost(any(), any(), any());
    }

    // ---------- operações sem custo ----------

    @Test
    void withoutCost_listsTheActiveSeasonOperationsOfTheField_askingTheFacadeForTheContextUser() {
        Field field = Field.builder().id(3L).identification("Talhão Norte").build();
        when(resolver.resolve(USER, "Talhão Norte")).thenReturn(new FieldNameResolver.Resolution(field, null));
        when(cycles.findActiveCycle(3L, USER)).thenReturn(Optional.of(Cycle.builder().id(5L).build()));
        when(operations.listWithoutCostByCycle(eq(5L), any(Pageable.class), eq(USER)))
                .thenReturn(new PageImpl<>(List.of(operation(OperationStatus.COMPLETED, "feito", null))));

        OperationsWithoutCostToolResult result = lookup.listOperationsWithoutCost("Talhão Norte", context);

        assertThat(result.operations()).singleElement().satisfies(found -> {
            assertThat(found.id()).isEqualTo(7L);
            assertThat(found.type()).isEqualTo("Pulverização");
            assertThat(found.status()).isEqualTo("Concluída");
        });
    }

    @Test
    void withoutCost_fieldWithoutActiveSeason_saysSo() {
        Field field = Field.builder().id(3L).identification("Talhão Norte").build();
        when(resolver.resolve(USER, "Talhão Norte")).thenReturn(new FieldNameResolver.Resolution(field, null));
        when(cycles.findActiveCycle(3L, USER)).thenReturn(Optional.empty());

        OperationsWithoutCostToolResult result = lookup.listOperationsWithoutCost("Talhão Norte", context);

        assertThat(result.message()).contains("não tem safra em andamento");
        verify(operations, never()).listWithoutCostByCycle(any(), any(), any());
    }

    @Test
    void withoutCost_fieldNotFound_offersButtons() {
        when(resolver.resolve(USER, "Talhão 9")).thenReturn(new FieldNameResolver.Resolution(null,
                "Talhão 'Talhão 9' não encontrado para este usuário.", List.of("Talhão Norte")));

        OperationsWithoutCostToolResult result = lookup.listOperationsWithoutCost("Talhão 9", context);

        assertThat(result.operations()).isEmpty();
        assertThat(events).anyMatch(event -> event.contains("\"event\":\"choices\""));
    }
}
