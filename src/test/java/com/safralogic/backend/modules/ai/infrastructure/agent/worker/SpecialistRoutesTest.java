package com.safralogic.backend.modules.ai.infrastructure.agent.worker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import com.safralogic.backend.modules.ai.application.port.Specialist;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.agronomy.SimpleAgroWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.inventory.InventoryWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.OperationWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.SoilAnalysisWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.FarmWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.FieldWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.ProducerWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.season.SeasonWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation.SoilCalculationWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.visit.VisitWorker;

/**
 * Protege a escolha do especialista pela rota: cada um dos dez atende uma rota só sua e abre o fluxo
 * certo. Duas rotas iguais fariam a aplicação mandar a conversa para o especialista errado.
 */
class SpecialistRoutesTest {

    private final ChatClient client = mock(ChatClient.class);
    private final ToolCallEventBus bus = new ToolCallEventBus();

    private Map<RouteDecision, FlowState> expectedFlows() {
        Map<RouteDecision, FlowState> expected = new LinkedHashMap<>();
        expected.put(RouteDecision.PRODUCER, FlowState.REGISTRATION_ACTIVE);
        expected.put(RouteDecision.FARM, FlowState.FARM_ACTIVE);
        expected.put(RouteDecision.FIELD, FlowState.FIELD_ACTIVE);
        expected.put(RouteDecision.OPERATION, FlowState.OPERATION_ACTIVE);
        expected.put(RouteDecision.SOIL_ANALYSIS, FlowState.SOIL_ANALYSIS_ACTIVE);
        expected.put(RouteDecision.VISIT, FlowState.VISIT_ACTIVE);
        expected.put(RouteDecision.SEASON_RESULT, FlowState.SEASON_ACTIVE);
        expected.put(RouteDecision.SOIL_CALCULATION, FlowState.SOIL_CALCULATION_ACTIVE);
        expected.put(RouteDecision.INVENTORY, FlowState.INVENTORY_ACTIVE);
        expected.put(RouteDecision.SIMPLE_AGRO, FlowState.SIMPLE_AGRO_ACTIVE);
        return expected;
    }

    private List<Specialist> specialists() {
        return List.of(
                new ProducerWorker(client, bus),
                new FarmWorker(client, bus),
                new FieldWorker(client, bus),
                new OperationWorker(client, bus, Clock.systemUTC()),
                new SoilAnalysisWorker(client, bus, (conversationId, question, shownText) -> { }),
                new VisitWorker(client, bus, Clock.systemUTC()),
                new SeasonWorker(client, bus, (conversationId, question, shownText) -> { }),
                new SoilCalculationWorker(client, bus, (conversationId, question, shownText) -> { }, Clock.systemUTC()),
                new InventoryWorker(client, bus),
                new SimpleAgroWorker(client, bus, List.of()));
    }

    @Test
    void route_tenSpecialists_allRoutesAreDifferent() {
        assertThat(specialists()).extracting(Specialist::route)
                .doesNotHaveDuplicates()
                .containsExactlyInAnyOrderElementsOf(expectedFlows().keySet());
    }

    @Test
    void flow_eachSpecialist_opensItsOwnFlow() {
        Map<RouteDecision, FlowState> actual = new LinkedHashMap<>();
        specialists().forEach(s -> actual.put(s.route(), s.flow()));

        assertThat(actual).isEqualTo(expectedFlows());
    }
}
