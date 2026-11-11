package com.safralogic.backend.modules.ai.infrastructure.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.application.service.FlowStateService;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.FarmCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.RescheduleOperationRequest;
import com.safralogic.backend.modules.ai.infrastructure.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.tools.operation.OperationTools;
import com.safralogic.backend.modules.ai.infrastructure.tools.registration.FarmTools;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.farm.application.service.CreateFarmService;
import com.safralogic.backend.modules.farm.application.service.FindFarmsByUserIdService;
import com.safralogic.backend.modules.operation.application.facade.OperationModuleFacade;
import com.safralogic.backend.modules.producer.application.service.SearchProducerService;
import com.safralogic.backend.modules.producer.domain.entity.Producer;

/**
 * O protocolo que o front recebe das ferramentas do chat: os mesmos nomes de evento, na mesma ordem, com o
 * mesmo conteúdo de antes de existir {@link ToolCalls}. Os textos esperados abaixo são os literais que cada
 * ferramenta escrevia à mão.
 */
class ToolCallEventsProtocolTest {

    private static final String USER = "kc-dono";
    private static final String START_FARM = "{\"event\":\"tool_start\",\"tool\":\"createFarm\"}";
    private static final String DONE_FARM = "{\"event\":\"tool_done\",\"tool\":\"createFarm\"}";
    private static final String ERROR_FARM = "{\"event\":\"tool_error\",\"tool\":\"createFarm\"}";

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
        String result = ToolCalls.track(bus, "req-1", "createFarm", () -> "ok");

        assertThat(result).isEqualTo("ok");
        assertThat(events).containsExactly(ev(START_FARM), ev(DONE_FARM));
    }

    @Test
    void track_handledRefusal_startThenError_andReturnsTheMessage() {
        String result = ToolCalls.track(bus, "req-1", "createFarm", call -> call.fail("Erro: não achei"));

        assertThat(result).isEqualTo("Erro: não achei");
        assertThat(events).containsExactly(ev(START_FARM), ev(ERROR_FARM));
    }

    @Test
    void track_exception_startThenError_andTheExceptionContinues() {
        IllegalStateException boom = new IllegalStateException("boom");

        assertThatThrownBy(() -> ToolCalls.track(bus, "req-1", "createFarm", () -> {
            throw boom;
        })).isSameAs(boom);

        assertThat(events).containsExactly(ev(START_FARM), ev(ERROR_FARM));
    }

    @Test
    void trackVoid_runsTheBodyAndEmitsDone() {
        List<String> ran = new ArrayList<>();

        ToolCalls.trackVoid(bus, "req-1", "createFarm", () -> ran.add("x"));

        assertThat(ran).hasSize(1);
        assertThat(events).containsExactly(ev(START_FARM), ev(DONE_FARM));
    }

    @Test
    void track_withoutRequestId_emitsNothingAndStillRuns() {
        ToolCallEventBus real = new ToolCallEventBus();

        assertThat(ToolCalls.track(real, null, "createFarm", () -> "ok")).isEqualTo("ok");
    }

    // ---------- uma ferramenta de cadastro

    private FarmTools farmTools(CreateFarmService create, SearchProducerService search) {
        return new FarmTools(create, search, bus, new FlowStateService(), mock(FindFarmsByUserIdService.class));
    }

    private static Producer producer() {
        return Producer.builder().id(7L).name("João").build();
    }

    @Test
    void createFarm_success_emitsStartThenDone() {
        SearchProducerService search = mock(SearchProducerService.class);
        when(search.execute(USER, "João")).thenReturn(List.of(producer()));

        farmTools(mock(CreateFarmService.class), search)
                .createFarm(new FarmCreationRequest("Esperança", "Sorriso", "MT", "João"), context);

        assertThat(events).containsExactly(ev(START_FARM), ev(DONE_FARM));
    }

    @Test
    void createFarm_producerNotFound_emitsStartThenError_andReturnsTheMessage() {
        SearchProducerService search = mock(SearchProducerService.class);
        when(search.execute(USER, "João")).thenReturn(List.of());

        String result = farmTools(mock(CreateFarmService.class), search)
                .createFarm(new FarmCreationRequest("Esperança", "Sorriso", "MT", "João"), context);

        assertThat(result).isEqualTo("Erro: Produtor 'João' não encontrado.");
        assertThat(events).containsExactly(ev(START_FARM), ev(ERROR_FARM));
    }

    @Test
    void createFarm_serviceThrows_emitsStartThenError_andRethrows() {
        SearchProducerService search = mock(SearchProducerService.class);
        when(search.execute(USER, "João")).thenReturn(List.of(producer()));
        CreateFarmService create = mock(CreateFarmService.class);
        doThrow(new IllegalStateException("falha")).when(create).execute(any());

        assertThatThrownBy(() -> farmTools(create, search)
                .createFarm(new FarmCreationRequest("Esperança", "Sorriso", "MT", "João"), context))
                .isInstanceOf(IllegalStateException.class);

        assertThat(events).containsExactly(ev(START_FARM), ev(ERROR_FARM));
    }

    // ---------- uma ferramenta que devolve a falha como texto (e não relança)

    @Test
    void rescheduleOperation_invalidDate_emitsStartThenError_andReturnsAFixedMessage() {
        OperationTools tools = new OperationTools(bus, mock(OperationModuleFacade.class),
                mock(FieldNameResolver.class), mock(CycleFindPort.class));

        String result = tools.rescheduleOperation(new RescheduleOperationRequest(5L, "não-é-data", "08:00"), context);

        assertThat(result).startsWith("Erro ao reagendar operação");
        assertThat(events).containsExactly(
                ev("{\"event\":\"tool_start\",\"tool\":\"rescheduleOperation\"}"),
                ev("{\"event\":\"tool_error\",\"tool\":\"rescheduleOperation\"}"));
    }

    @Test
    void rescheduleOperation_success_emitsStartThenDone() {
        OperationTools tools = new OperationTools(bus, mock(OperationModuleFacade.class),
                mock(FieldNameResolver.class), mock(CycleFindPort.class));

        String result = tools.rescheduleOperation(new RescheduleOperationRequest(5L, "2026-12-01", "08:00"), context);

        assertThat(result).isEqualTo("Operação reagendada com sucesso para 2026-12-01 às 08:00.");
        assertThat(events).containsExactly(
                ev("{\"event\":\"tool_start\",\"tool\":\"rescheduleOperation\"}"),
                ev("{\"event\":\"tool_done\",\"tool\":\"rescheduleOperation\"}"));
    }
}
