package com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation;

import java.time.Clock;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.application.service.FlowStateService;
import com.safralogic.backend.modules.ai.application.service.PendingActionFixtures;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.OperationByFieldNameCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.application.facade.CycleQueryFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.application.facade.OperationModuleFacade;
import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

/**
 * Regras da operação agendada pelo chat: o que cada tipo exige, o que acontece sem ciclo ativo e que nada é
 * gravado quando falta dado. O modelo não participa: a ferramenta é chamada direto.
 */
class OperationToolsCreateRulesTest {

    private static final String USER = "kc-dono";
    private static final String ERROR_EVENT = ToolCalls.event("tool_error", AssistantTool.CREATE_OPERATION);

    private final List<String> events = new ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };
    private final FieldNameResolver resolver = mock(FieldNameResolver.class);
    private final CycleQueryFacade cycles = mock(CycleQueryFacade.class);
    private final OperationModuleFacade operations = mock(OperationModuleFacade.class);
    private final PendingActionFixtures.Setup actions = PendingActionFixtures.setup();
    private final FlowStateService flow = new FlowStateService();
    private final OperationTools tools = new OperationTools(bus, operations, resolver, cycles,
            mock(FieldModuleFacade.class), actions.service, flow, Clock.systemDefaultZone());
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));

    private final Field field = Field.builder().id(1L).farmId(3L).identification("Talhão 1").build();

    private void fieldIsFound() {
        when(resolver.resolve(USER, "Talhão 1")).thenReturn(new FieldNameResolver.Resolution(field, null));
    }

    private static OperationByFieldNameCreationRequest planting(String product, String dosage) {
        return new OperationByFieldNameCreationRequest("Talhão 1", OperationType.PLANTING, "2026-11-20", "08:00",
                new BigDecimal("10"), "Trator", "João", product, dosage, null, null, null, null);
    }

    private static OperationByFieldNameCreationRequest harvesting(String variety, BigDecimal yield,
            BigDecimal moisture, String destination) {
        return new OperationByFieldNameCreationRequest("Talhão 1", OperationType.HARVESTING, "2026-11-20", "08:00",
                new BigDecimal("10"), "Colheitadeira", "João", null, null, variety, yield, moisture, destination);
    }

    @Test
    void planting_withoutProductOrDosage_asksForThem_andSchedulesNothing() {
        fieldIsFound();

        assertThat(tools.createOperationByFieldName(planting(null, "2 kg/ha"), context))
                .contains("Produto/Descrição e a Dosagem");
        assertThat(tools.createOperationByFieldName(planting("Soja", " "), context))
                .contains("Produto/Descrição e a Dosagem");

        verifyNoInteractions(operations, cycles);
    }

    @Test
    void withoutTheArea_asksForItInsteadOfFailingOnTheSummary() {
        OperationByFieldNameCreationRequest noArea = new OperationByFieldNameCreationRequest("Talhão 1",
                OperationType.PLANTING, "2026-11-20", "08:00", null, "Trator", "João", "Soja", "2 kg/ha", null, null,
                null, null);

        assertThat(tools.createOperationByFieldName(noArea, context)).isEqualTo("Informe a área do talhão em hectares.");

        assertThat(events).contains(ERROR_EVENT);
        assertThat(actions.store.all()).isEmpty();
        verifyNoInteractions(operations, cycles);
    }

    @Test
    void harvesting_missingAnyOfTheFourFields_asksForThem_andSchedulesNothing() {
        fieldIsFound();
        BigDecimal yield = new BigDecimal("60");
        BigDecimal moisture = new BigDecimal("13");

        for (OperationByFieldNameCreationRequest incomplete : List.of(
                harvesting(null, yield, moisture, "Silo"),
                harvesting("Soja TMG", null, moisture, "Silo"),
                harvesting("Soja TMG", yield, null, "Silo"),
                harvesting("Soja TMG", yield, moisture, " "))) {
            assertThat(tools.createOperationByFieldName(incomplete, context)).contains("preciso que informe");
        }

        verifyNoInteractions(operations, cycles);
    }

    @Test
    void harvesting_doesNotNeedProductOrDosage_andOnlyProposesUntilTheConfirm() {
        fieldIsFound();
        when(cycles.findActiveCycle(1L, USER)).thenReturn(Optional.of(Cycle.builder().id(9L).name("Safra 25/26").build()));

        String message = tools.createOperationByFieldName(
                harvesting("Soja TMG", new BigDecimal("60"), new BigDecimal("13"), "Silo"), context);

        assertThat(message).contains("Proposta registrada").contains("NADA foi gravado");
        verify(operations, never()).createOperation(any());
        assertThat(actions.store.last().summaryLines()).contains("Talhão: Talhão 1", "Safra: Safra 25/26",
                "Destino: Silo");

        actions.service.confirm(actions.store.last().id(), USER);

        ArgumentCaptor<CreateOperationDomainRequest> captor = ArgumentCaptor.forClass(CreateOperationDomainRequest.class);
        verify(operations).createOperation(captor.capture());
        assertThat(captor.getValue().cycleId()).isEqualTo(9L);
        assertThat(captor.getValue().type()).isEqualTo(OperationType.HARVESTING);
        assertThat(captor.getValue().userId()).isEqualTo(USER);
    }

    @Test
    void validationRefusal_endsTheToolCallAsAnError() {
        fieldIsFound();

        tools.createOperationByFieldName(planting(null, null), context);

        assertThat(events).last().isEqualTo(ERROR_EVENT);
    }

    @Test
    void fieldWithoutAnActiveCycle_schedulesNothing_andTheUserGetsAnErrorMessage() {
        fieldIsFound();
        when(cycles.findActiveCycle(1L, USER)).thenReturn(Optional.empty());

        String message = tools.createOperationByFieldName(planting("Soja", "2 kg/ha"), context);

        assertThat(message).startsWith("Erro ao agendar operação");
        verify(operations, never()).createOperation(any());
        assertThat(events).last().isEqualTo(ERROR_EVENT);
    }

    @Test
    void invalidDate_schedulesNothing() {
        fieldIsFound();
        when(cycles.findActiveCycle(1L, USER)).thenReturn(Optional.of(Cycle.builder().id(9L).build()));
        OperationByFieldNameCreationRequest badDate = new OperationByFieldNameCreationRequest("Talhão 1",
                OperationType.PLANTING, "20/11/2026", "08:00", new BigDecimal("10"), "Trator", "João", "Soja",
                "2 kg/ha", null, null, null, null);

        String message = tools.createOperationByFieldName(badDate, context);

        assertThat(message).startsWith("Erro ao agendar operação");
        verify(operations, never()).createOperation(any());
    }

    @Test
    void createOperationByFieldName_successfulProposal_endsTheOperationFlow() {
        fieldIsFound();
        when(cycles.findActiveCycle(1L, USER)).thenReturn(Optional.of(Cycle.builder().id(9L).name("Safra 25/26").build()));
        flow.setFlow(USER, FlowState.OPERATION_ACTIVE);

        tools.createOperationByFieldName(planting("Soja", "2 kg/ha"), context);

        assertThat(flow.getFlow(USER)).isEqualTo(FlowState.NONE);
    }

    @Test
    void createOperationByFieldName_refusedOrIncompleteProposal_keepsTheOperationFlowToAskAgain() {
        fieldIsFound();
        flow.setFlow(USER, FlowState.OPERATION_ACTIVE);

        tools.createOperationByFieldName(planting(null, null), context);

        assertThat(flow.getFlow(USER)).isEqualTo(FlowState.OPERATION_ACTIVE);
    }
}
