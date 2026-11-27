package com.safralogic.backend.modules.ai.infrastructure.agent.event;

import java.time.Clock;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.safralogic.backend.modules.cycle.application.facade.CycleQueryFacade;
import com.safralogic.backend.modules.producer.application.facade.ProducerQueryFacade;
import com.safralogic.backend.modules.farm.application.facade.FarmQueryFacade;
import com.safralogic.backend.modules.ai.application.service.FlowStateService;
import com.safralogic.backend.modules.ai.application.service.PendingActionFixtures;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.FarmCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.RescheduleOperationRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.OperationTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration.FarmTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration.FarmNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration.ProducerNameResolver;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;
import org.springframework.data.domain.Page;
import java.time.LocalDate;
import java.time.LocalTime;
import com.safralogic.backend.modules.operation.application.facade.OperationModuleFacade;
import com.safralogic.backend.modules.producer.domain.entity.Producer;

/**
 * O protocolo que o front recebe das ferramentas do chat: os mesmos nomes de evento, na mesma ordem, com o
 * mesmo conteúdo de antes de existir {@link ToolCalls}. Os textos esperados abaixo são os literais que cada
 * ferramenta escrevia à mão.
 */
class ToolCallEventsProtocolTest {

    private static final String USER = "kc-dono";
    private static final String START_FARM = event("tool_start");
    private static final String DONE_FARM = event("tool_done");
    private static final String ERROR_FARM = event("tool_error");

    /** O evento como o front recebe: o nome técnico em {@code tool} e, ao lado, o nome em português, o carregamento e o ícone. */
    private static String event(String name) {
        return "{\"event\":\"" + name + "\",\"tool\":\"createFarm\",\"label\":\"Cadastro de fazenda\","
                + "\"loading\":\"Preparando o cadastro da fazenda…\",\"icon\":\"tractor\"}";
    }

    private final List<String> events = new ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(requestId + " " + eventJson);
        }
    };
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));

    private static String ev(String json) {
        return "req-1 " + json;
    }

    // ---------- o utilitário

    @Test
    void track_normalReturn_startThenDone() {
        String result = ToolCalls.track(bus, "req-1", AssistantTool.CREATE_FARM, () -> "ok");

        assertThat(result).isEqualTo("ok");
        assertThat(events).containsExactly(ev(START_FARM), ev(DONE_FARM));
    }

    @Test
    void track_handledRefusal_startThenError_andReturnsTheMessage() {
        String result = ToolCalls.track(bus, "req-1", AssistantTool.CREATE_FARM, call -> call.fail("Erro: não achei"));

        assertThat(result).isEqualTo("Erro: não achei");
        assertThat(events).containsExactly(ev(START_FARM), ev(ERROR_FARM));
    }

    @Test
    void track_exception_startThenError_andTheExceptionContinues() {
        IllegalStateException boom = new IllegalStateException("boom");

        assertThatThrownBy(() -> ToolCalls.track(bus, "req-1", AssistantTool.CREATE_FARM, () -> {
            throw boom;
        })).isSameAs(boom);

        assertThat(events).containsExactly(ev(START_FARM), ev(ERROR_FARM));
    }

    @Test
    void trackVoid_runsTheBodyAndEmitsDone() {
        List<String> ran = new ArrayList<>();

        ToolCalls.trackVoid(bus, "req-1", AssistantTool.CREATE_FARM, () -> ran.add("x"));

        assertThat(ran).hasSize(1);
        assertThat(events).containsExactly(ev(START_FARM), ev(DONE_FARM));
    }

    @Test
    void track_withoutRequestId_emitsNothingAndStillRuns() {
        ToolCallEventBus real = new ToolCallEventBus();

        assertThat(ToolCalls.track(real, null, AssistantTool.CREATE_FARM, () -> "ok")).isEqualTo("ok");
    }

    @Test
    void track_everyTool_emiteJsonValidoComOsQuatroCampos() {
        JsonMapper json = JsonMapper.builder().build();
        for (AssistantTool tool : AssistantTool.values()) {
            events.clear();

            ToolCalls.track(bus, "req-1", tool, () -> "ok");

            assertThat(events).hasSize(2);
            for (String line : events) {
                JsonNode node = json.readTree(line.substring("req-1 ".length()));
                assertThat(node.get("tool").asString()).isEqualTo(tool.toolName());
                assertThat(node.get("label").asString()).isEqualTo(tool.label());
                assertThat(node.get("loading").asString()).isEqualTo(tool.loading());
                assertThat(node.get("icon").asString()).isEqualTo(tool.icon());
            }
        }
    }

    // ---------- uma ferramenta de cadastro

    private final PendingActionFixtures.Setup actions = PendingActionFixtures.setup();
    private final ProducerQueryFacade producerQuery = mock(ProducerQueryFacade.class);

    private FarmTools farmTools(FarmModuleFacade create, ProducerModuleFacade producers) {
        when(producerQuery.listProducers(eq(USER), anyInt())).thenReturn(List.of());
        return new FarmTools(create, mock(FarmQueryFacade.class), new ProducerNameResolver(producerQuery), mock(FarmNameResolver.class), bus,
                new FlowStateService(), actions.service);
    }

    private OperationTools operationTools(OperationModuleFacade operations, FieldModuleFacade fields) {
        return new OperationTools(bus, operations, mock(FieldNameResolver.class), mock(CycleQueryFacade.class), fields,
                actions.service, new FlowStateService(), Clock.systemDefaultZone());
    }

    private static Producer producer() {
        return Producer.builder().id(7L).name("João").build();
    }

    @Test
    void createFarm_success_emitsStartThenDone() {
        ProducerModuleFacade search = mock(ProducerModuleFacade.class);
        when(producerQuery.findProducersByName(USER, "João")).thenReturn(List.of(producer()));

        farmTools(mock(FarmModuleFacade.class), search)
                .createFarm(new FarmCreationRequest("Esperança", "Sorriso", "MT", "João"), context);

        // Propor termina como tool_done e acrescenta o cartão de Confirmar entre o início e o fim.
        assertThat(events).hasSize(3);
        assertThat(events.get(0)).isEqualTo(ev(START_FARM));
        assertThat(events.get(1)).startsWith("req-1 {\"event\":\"pending_action\"");
        assertThat(events.get(2)).isEqualTo(ev(DONE_FARM));
    }

    @Test
    void createFarm_producerNotFound_emitsStartThenError_andReturnsTheMessage() {
        ProducerModuleFacade search = mock(ProducerModuleFacade.class);
        when(producerQuery.findProducersByName(USER, "João")).thenReturn(List.of());

        String result = farmTools(mock(FarmModuleFacade.class), search)
                .createFarm(new FarmCreationRequest("Esperança", "Sorriso", "MT", "João"), context);

        // Sem produtor e sem nenhum cadastrado para oferecer, o aviso segue como recusa (tool_error).
        assertThat(result).isEqualTo("Não encontrei nenhum registro de produtor para 'João'. Nada foi gravado.");
        assertThat(events).containsExactly(ev(START_FARM), ev(ERROR_FARM));
    }

    @Test
    void createFarm_searchThrows_emitsStartThenError_andRethrows() {
        ProducerModuleFacade search = mock(ProducerModuleFacade.class);
        when(producerQuery.findProducersByName(USER, "João")).thenThrow(new IllegalStateException("falha"));

        assertThatThrownBy(() -> farmTools(mock(FarmModuleFacade.class), search)
                .createFarm(new FarmCreationRequest("Esperança", "Sorriso", "MT", "João"), context))
                .isInstanceOf(IllegalStateException.class);

        assertThat(events).containsExactly(ev(START_FARM), ev(ERROR_FARM));
    }

    // ---------- uma ferramenta que devolve a falha como texto (e não relança)

    @Test
    void rescheduleOperation_invalidDate_emitsStartThenError_andReturnsAFixedMessage() {
        OperationTools tools = operationTools(mock(OperationModuleFacade.class), mock(FieldModuleFacade.class));

        String result = tools.rescheduleOperation(new RescheduleOperationRequest(5L, "não-é-data", "08:00"), context);

        assertThat(result).startsWith("Erro ao reagendar operação");
        assertThat(events).containsExactly(
                ev(ToolCalls.event("tool_start", AssistantTool.RESCHEDULE_OPERATION)),
                ev(ToolCalls.event("tool_error", AssistantTool.RESCHEDULE_OPERATION)));
    }

    @Test
    void rescheduleOperation_success_emitsStartThenDone() {
        OperationModuleFacade operations = mock(OperationModuleFacade.class);
        FieldModuleFacade fields = mock(FieldModuleFacade.class);
        when(operations.findOperationById(5L, USER)).thenReturn(Operation.builder().id(5L).fieldId(1L)
                .type(OperationType.PLANTING).date(LocalDate.of(2026, 11, 20)).time(LocalTime.of(8, 0)).build());
        when(fields.findFieldById(1L, USER)).thenReturn(Field.builder().id(1L).identification("Talhão 1").build());
        OperationTools tools = operationTools(operations, fields);

        String result = tools.rescheduleOperation(new RescheduleOperationRequest(5L, "2026-12-01", "08:00"), context);

        assertThat(result).contains("Proposta registrada").contains("NADA foi gravado");
        assertThat(events).hasSize(3);
        assertThat(events.get(0)).isEqualTo(ev(ToolCalls.event("tool_start", AssistantTool.RESCHEDULE_OPERATION)));
        assertThat(events.get(1)).startsWith("req-1 {\"event\":\"pending_action\"");
        assertThat(events.get(2)).isEqualTo(ev(ToolCalls.event("tool_done", AssistantTool.RESCHEDULE_OPERATION)));
    }
}
