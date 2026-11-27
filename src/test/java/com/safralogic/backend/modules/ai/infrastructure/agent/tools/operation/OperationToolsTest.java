package com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.application.service.PendingActionFixtures;
import com.safralogic.backend.modules.ai.application.service.PendingActionService;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.field.application.facade.OwnedFieldFinder;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.OperationDetailsToolResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.RescheduleOperationRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.operation.application.facade.OperationAssistantAccess;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;

/**
 * SEC-04: as ferramentas de operação usam o usuário do contexto do servidor.
 * O modelo não tem parâmetro para informar (nem trocar) o dono dos dados.
 */
@ExtendWith(MockitoExtension.class)
class OperationToolsTest {

    @Spy
    private ToolCallEventBus toolCallEventBus = new ToolCallEventBus();
    @Mock
    private OperationAssistantAccess operationAssistant;
    @Mock
    private OwnedFieldFinder fieldFinder;
    @Mock
    private FieldNameResolver fieldNameResolver;
    @Mock
    private com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade cycleFacade;
    private final PendingActionFixtures.Setup actions = PendingActionFixtures.setup();
    @Spy
    private PendingActionService pendingActionService = actions.service;

    /** "Hoje" é 21/03/2026 em Brasília. */
    @Spy
    private Clock clock = Clock.fixed(Instant.parse("2026-03-21T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));

    @InjectMocks
    private OperationTools tools;

    private static ToolContext contextOf(String userId) {
        return new ToolContext(ExtractUtils.toolContext("req-1", userId));
    }

    @Test
    void listScheduledOperations_usesTheUserFromTheContext() {
        OperationResponseDetails details = new OperationResponseDetails("Plantio", LocalDate.of(2026, 3, 21),
                LocalTime.of(7, 30), "Pendente", "A1", "Fazenda Sol", "Sorriso", "MT", "Ana");
        when(operationAssistant.listScheduled("kc-dono")).thenReturn(List.of(details));

        List<OperationDetailsToolResult> result = tools.listScheduledOperations(contextOf("kc-dono"));

        assertThat(result).containsExactly(OperationDetailsToolResult.from(details, LocalDate.of(2026, 3, 21)));
        verify(operationAssistant).listScheduled("kc-dono");
    }

    @Test
    void listScheduledOperations_pendingBeforeToday_isMarkedOverdue() {
        when(operationAssistant.listScheduled("kc-dono")).thenReturn(List.of(
                pendingOn(LocalDate.of(2026, 3, 19)), pendingOn(LocalDate.of(2026, 3, 21)),
                pendingOn(LocalDate.of(2026, 3, 25))));

        List<OperationDetailsToolResult> result = tools.listScheduledOperations(contextOf("kc-dono"));

        assertThat(result).extracting(OperationDetailsToolResult::overdue).containsExactly(true, false, false);
    }

    private static OperationResponseDetails pendingOn(LocalDate date) {
        return new OperationResponseDetails("Plantio", date, LocalTime.of(7, 30), "Pendente", "A1", "Fazenda Sol",
                "Sorriso", "MT", "Ana");
    }

    @Test
    void listScheduledOperations_withoutUserInContext_doesNotCallTheService() {
        ToolContext withoutUser = new ToolContext(Map.of("requestId", "req-1"));

        assertThatThrownBy(() -> tools.listScheduledOperations(withoutUser))
                .isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(operationAssistant);
    }

    /** A operação guardada no sistema: relida a cada leitura e trocada por cada reagendamento gravado. */
    private final java.util.concurrent.atomic.AtomicReference<Operation> stored = new java.util.concurrent.atomic.AtomicReference<>();

    private static Operation operation(LocalDate date, LocalTime time) {
        return Operation.builder().id(7L).fieldId(3L).type(OperationType.SPRAYING).date(date).time(time).build();
    }

    private void operationIsScheduledFor(LocalDate date, LocalTime time) {
        stored.set(operation(date, time));
        org.mockito.Mockito.lenient().when(operationAssistant.findOperationById(7L, "kc-dono"))
                .thenAnswer(invocation -> stored.get());
        org.mockito.Mockito.lenient()
                .when(operationAssistant.rescheduleOperation(org.mockito.ArgumentMatchers.eq(7L),
                        org.mockito.ArgumentMatchers.eq("kc-dono"), any(), any()))
                .thenAnswer(invocation -> {
                    stored.set(operation(invocation.getArgument(2), invocation.getArgument(3)));
                    return stored.get();
                });
        org.mockito.Mockito.lenient().when(fieldFinder.findFieldById(3L, "kc-dono"))
                .thenReturn(Field.builder().id(3L).identification("Talhão Norte").build());
    }

    @Test
    void rescheduleOperation_onlyProposes_andTheConfirmWritesWithTheUserFromTheContext() {
        operationIsScheduledFor(LocalDate.of(2026, 9, 20), LocalTime.of(7, 0));
        RescheduleOperationRequest request = new RescheduleOperationRequest(7L, "2026-10-01", "08:30");

        String message = tools.rescheduleOperation(request, contextOf("kc-dono"));

        verify(operationAssistant, never()).rescheduleOperation(any(), any(), any(), any());
        assertThat(message).contains("NADA foi gravado");
        assertThat(actions.store.last().summaryLines()).containsExactly(
                "Operação: Pulverização no talhão Talhão Norte", "De: 20/09/2026 às 07:00", "Para: 01/10/2026 às 08:30");

        actions.service.confirm(actions.store.last().id(), "kc-dono");

        verify(operationAssistant).rescheduleOperation(7L, "kc-dono", LocalDate.of(2026, 10, 1), LocalTime.of(8, 30));
    }

    @Test
    void rescheduleOperation_undoPutsTheOriginalDateAndTimeBack() {
        operationIsScheduledFor(LocalDate.of(2026, 9, 20), LocalTime.of(7, 0));
        tools.rescheduleOperation(new RescheduleOperationRequest(7L, "2026-10-01", "08:30"), contextOf("kc-dono"));
        var saved = actions.service.confirm(actions.store.last().id(), "kc-dono");

        var undone = actions.service.undo(saved.undoActionId(), "kc-dono");

        assertThat(undone.status()).isEqualTo(com.safralogic.backend.modules.ai.domain.enums.ActionStatus.UNDONE);
        verify(operationAssistant).rescheduleOperation(7L, "kc-dono", LocalDate.of(2026, 9, 20), LocalTime.of(7, 0));
        assertThat(stored.get().getDate()).isEqualTo(LocalDate.of(2026, 9, 20));
    }

    @Test
    void rescheduleOperation_undoAfterSomeoneRescheduledAgain_failsAndWritesNothing() {
        operationIsScheduledFor(LocalDate.of(2026, 9, 20), LocalTime.of(7, 0));
        tools.rescheduleOperation(new RescheduleOperationRequest(7L, "2026-10-01", "08:30"), contextOf("kc-dono"));
        var saved = actions.service.confirm(actions.store.last().id(), "kc-dono");
        // Em outra tela, a pessoa remarcou só a hora: voltar a data velha apagaria essa remarcação.
        stored.set(operation(LocalDate.of(2026, 10, 1), LocalTime.of(14, 0)));

        var undone = actions.service.undo(saved.undoActionId(), "kc-dono");

        assertThat(undone.status()).isEqualTo(com.safralogic.backend.modules.ai.domain.enums.ActionStatus.FAILED);
        assertThat(undone.message()).isEqualTo("O registro mudou depois da alteração; o desfazer foi cancelado.");
        verify(operationAssistant, org.mockito.Mockito.times(1)).rescheduleOperation(any(), any(), any(), any());
        assertThat(stored.get().getTime()).isEqualTo(LocalTime.of(14, 0));
    }

    @Test
    void rescheduleOperation_changingOnlyTheTime_undoesOnlyTheTime() {
        operationIsScheduledFor(LocalDate.of(2026, 9, 20), LocalTime.of(7, 0));
        tools.rescheduleOperation(new RescheduleOperationRequest(7L, "2026-09-20", "08:30"), contextOf("kc-dono"));
        var saved = actions.service.confirm(actions.store.last().id(), "kc-dono");

        actions.service.undo(saved.undoActionId(), "kc-dono");

        verify(operationAssistant).rescheduleOperation(7L, "kc-dono", LocalDate.of(2026, 9, 20), LocalTime.of(7, 0));
    }

    @Test
    void secondProposalInTheSameRequest_isRefusedAndTheFirstCardStaysAlive() {
        operationIsScheduledFor(LocalDate.of(2026, 9, 20), LocalTime.of(7, 0));
        ToolContext sameRequest = contextOf("kc-dono");
        tools.rescheduleOperation(new RescheduleOperationRequest(7L, "2026-10-01", "08:30"), sameRequest);

        String second = tools.rescheduleOperation(new RescheduleOperationRequest(7L, "2026-10-05", "09:00"),
                sameRequest);

        assertThat(second).isEqualTo(
                "Uma alteração por vez: peça para a pessoa confirmar ou cancelar esta antes da próxima.");
        assertThat(actions.store.all()).hasSize(1);
        assertThat(actions.service.confirm(actions.store.last().id(), "kc-dono").status())
                .isEqualTo(com.safralogic.backend.modules.ai.domain.enums.ActionStatus.SAVED);
    }

    @Test
    void rescheduleOperation_toTheSameDateAndTime_proposesNothing() {
        operationIsScheduledFor(LocalDate.of(2026, 10, 1), LocalTime.of(8, 30));

        String message = tools.rescheduleOperation(new RescheduleOperationRequest(7L, "2026-10-01", "08:30"),
                contextOf("kc-dono"));

        assertThat(message).contains("Nada para alterar");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void rescheduleOperation_withoutUserInContext_doesNotCallTheService() {
        RescheduleOperationRequest request = new RescheduleOperationRequest(7L, "2026-10-01", "08:30");

        assertThatThrownBy(() -> tools.rescheduleOperation(request, new ToolContext(Map.of("requestId", "req-1"))))
                .isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(operationAssistant);
    }
}
