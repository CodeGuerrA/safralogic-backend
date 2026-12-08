package com.safralogic.backend.modules.ai.infrastructure.agent.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.MemoryAdvisor;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionService;

import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.CapturingChatModel;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation.SoilCalculationAgentConfig;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.alert.AlertTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.inventory.InventoryTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.inventory.InventoryWriteTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.OperationCompletionTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.OperationCostLookupTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.OperationCostTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.OperationTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.weather.WeatherTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.inventory.InventoryAgentConfig;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.season.SeasonAgentConfig;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.visit.VisitAgentConfig;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.SoilAnalysisTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration.FarmLookupTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration.FarmMenuTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration.FieldMenuTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration.FarmTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration.FieldLookupTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration.FieldTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration.ProducerTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy.PlantingWindowTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy.SoilCalculationHistoryTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy.SoilCalculationTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.season.SeasonLaunchTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.season.SeasonTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.visit.VisitFinalizeTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.visit.VisitTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.privacy.DocumentMaskingFixtures;

/**
 * Menor privilégio (OWASP LLM01/LLM06): cada agente de worker oferece ao modelo só as ferramentas do
 * seu assunto. Texto injetado no fluxo de leitura de laudo não pode alcançar, por exemplo, a
 * ferramenta que reagenda operação ou cria produtor. Nenhuma chamada paga: o modelo é falso.
 */
class AiConfigToolPrivilegeTest {

    private final AiConfig config = new AiConfig();
    private final SessionService sessionService = DefaultSessionService.builder()
            .sessionRepository(InMemorySessionRepository.builder().build())
            .build();

    private static List<String> toolNamesSentTo(ChatClient agent, CapturingChatModel model) {
        // O advisor de memória exige o id da conversa, como os workers já passam.
        agent.prompt()
                .user("oi")
                .advisors(advisor -> advisor.param(MemoryAdvisor.CONVERSATION_ID, "u1"))
                .call()
                .content();
        // No Spring AI 2 o agente sem ferramentas manda a lista nula, não vazia.
        var callbacks = ((ToolCallingChatOptions) model.prompts().get(0).getOptions()).getToolCallbacks();
        return Optional.ofNullable(callbacks).orElse(List.of()).stream()
                .map(callback -> callback.getToolDefinition().name())
                .sorted()
                .toList();
    }

    @Test
    void farmAgent_writesOnlyFarms_andReadsFarmsAndFields() {
        var model = new CapturingChatModel("ok");
        var agent = config.farmAgent(ChatClient.builder(model), mock(FarmTools.class), mock(FarmLookupTools.class),
                mock(FieldLookupTools.class), mock(FarmMenuTools.class), sessionService, DocumentMaskingFixtures.advisor());

        assertThat(toolNamesSentTo(agent, model)).containsExactly("createFarm", "getFarms", "listFields", "showFarmMenu",
                "updateFarm");
    }

    @Test
    void fieldAgent_writesOnlyFields_andReadsFarmsAndFields() {
        var model = new CapturingChatModel("ok");
        var agent = config.fieldAgent(ChatClient.builder(model), mock(FieldTools.class), mock(FarmLookupTools.class),
                mock(FieldLookupTools.class), mock(FieldMenuTools.class), sessionService, DocumentMaskingFixtures.advisor());

        assertThat(toolNamesSentTo(agent, model)).containsExactly("createField", "getFarms", "listFields", "showFieldMenu",
                "updateField");
    }

    @Test
    void producerAgent_hasOnlyProducerTools() {
        var model = new CapturingChatModel("ok");
        var agent = config.producerAgent(ChatClient.builder(model), mock(ProducerTools.class), sessionService, DocumentMaskingFixtures.advisor());

        assertThat(toolNamesSentTo(agent, model)).containsExactly("createProducer", "listProducers", "updateProducer");
    }

    @Test
    void soilAnalysisAgent_cannotWriteAnything() {
        var model = new CapturingChatModel("ok");
        var agent = config.soilAnalysisAgent(ChatClient.builder(model), mock(SoilAnalysisTools.class), sessionService, DocumentMaskingFixtures.advisor());

        assertThat(toolNamesSentTo(agent, model))
                .containsExactly("extractSoilAnalysisData", "listSoilAnalysesByField");
    }

    @Test
    void visitAgent_canOnlyListVisits_andProposeSchedulingEditingOrFinalizing() {
        var model = new CapturingChatModel("ok");
        var agent = new VisitAgentConfig().visitAgent(ChatClient.builder(model), mock(VisitTools.class),
                mock(VisitFinalizeTools.class), sessionService, DocumentMaskingFixtures.advisor());

        assertThat(toolNamesSentTo(agent, model)).containsExactlyInAnyOrder("editVisit", "finalizeVisit",
                "listVisitsByField", "scheduleVisit");
    }

    @Test
    void seasonAgent_readsTheResult_andWritesOnlyByProposal() {
        var model = new CapturingChatModel("ok");
        var agent = new SeasonAgentConfig().seasonAgent(ChatClient.builder(model), mock(SeasonTools.class),
                mock(SeasonLaunchTools.class), sessionService, DocumentMaskingFixtures.advisor());

        assertThat(toolNamesSentTo(agent, model)).containsExactly("getSeasonResult", "recordHarvest", "startSeason");
    }

    @Test
    void soilCalculationAgent_isReadOnly_withTheFiveCalculations_thePlantingWindowAndTheHistory() {
        var model = new CapturingChatModel("ok");
        var agent = new SoilCalculationAgentConfig().soilCalculationAgent(ChatClient.builder(model),
                mock(SoilCalculationTools.class), mock(PlantingWindowTools.class), mock(SoilCalculationHistoryTools.class),
                sessionService, DocumentMaskingFixtures.advisor());

        assertThat(toolNamesSentTo(agent, model)).containsExactly("calculateGypsum", "calculateLiming",
                "evaluatePlantingDate", "getPlantingWindow", "interpretSoilLayer", "listSoilCalculationHistory",
                "recommendFertilization");
    }

    @Test
    void taskSnapshotAgent_hasNoTools() {
        var model = new CapturingChatModel("ok");
        var agent = config.taskSnapshotAgent(ChatClient.builder(model), DocumentMaskingFixtures.advisor());

        assertThat(toolNamesSentTo(agent, model)).isEmpty();
    }

    @Test
    void operationAgent_hasNoRegistrationOrSoilAnalysisTools() {
        var model = new CapturingChatModel("ok");
        var agent = operationAgent(model);

        assertThat(toolNamesSentTo(agent, model))
                .contains("createOperationByFieldName", "rescheduleOperation")
                .doesNotContain("createFarm", "createField", "createProducer", "extractSoilAnalysisData");
    }

    @Test
    void operationAgent_writesOnlyByProposal_andTheNewReadsAreWeatherAndAlerts() {
        var model = new CapturingChatModel("ok");
        var agent = operationAgent(model);

        assertThat(toolNamesSentTo(agent, model)).containsExactlyInAnyOrder("createOperationByFieldName",
                "rescheduleOperation", "searchPendingOperationsByField", "listOperationsByFieldName",
                "listScheduledOperations", "finalizeOperation", "registerOperationCost", "listOperationsWithoutCost",
                "assessOperationWeatherRisk", "getFarmForecast", "listAlerts", "countUnreadAlerts");
    }

    @Test
    void inventoryAgent_readsAndOnlyProposesPurchaseAndAdjustment() {
        var model = new CapturingChatModel("ok");
        var agent = new InventoryAgentConfig().inventoryAgent(ChatClient.builder(model), mock(InventoryTools.class),
                mock(InventoryWriteTools.class), sessionService, DocumentMaskingFixtures.advisor());

        assertThat(toolNamesSentTo(agent, model)).containsExactlyInAnyOrder("listInventoryItems",
                "listStockMovements", "registerStockEntry", "adjustStock");
    }

    private ChatClient operationAgent(CapturingChatModel model) {
        return config.operationAgent(ChatClient.builder(model), mock(OperationTools.class),
                mock(OperationCompletionTools.class), mock(OperationCostTools.class),
                mock(OperationCostLookupTools.class), mock(WeatherTools.class), mock(AlertTools.class), sessionService, DocumentMaskingFixtures.advisor());
    }
}
