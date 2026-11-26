package com.safralogic.backend.modules.ai.infrastructure.agent.worker.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;

import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;
import com.safralogic.backend.modules.ai.infrastructure.agent.config.RouterPromptFixtures;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.CapturingChatModel;

/**
 * O mapeamento da resposta do classificador para a rota. O modelo é um dublê que devolve um texto fixo:
 * nenhuma chamada paga. Vale a regra do código, e não o texto do prompt do classificador.
 */
class RouterWorkerTest {

    private static RouteDecision routeFor(String modelAnswer) {
        return new RouterWorker(ChatClient.create(new CapturingChatModel(modelAnswer)))
                .classify("mensagem", FlowState.NONE, FlowState.NONE, null).block();
    }

    @Test
    void eachRouteName_mapsToItsRoute() {
        assertThat(routeFor("PRODUCER")).isEqualTo(RouteDecision.PRODUCER);
        assertThat(routeFor("FARM")).isEqualTo(RouteDecision.FARM);
        assertThat(routeFor("FIELD")).isEqualTo(RouteDecision.FIELD);
        assertThat(routeFor("OPERATION")).isEqualTo(RouteDecision.OPERATION);
        assertThat(routeFor("SOIL_ANALYSIS")).isEqualTo(RouteDecision.SOIL_ANALYSIS);
        assertThat(routeFor("VISIT")).isEqualTo(RouteDecision.VISIT);
        assertThat(routeFor("SEASON_RESULT")).isEqualTo(RouteDecision.SEASON_RESULT);
        assertThat(routeFor("SOIL_CALCULATION")).isEqualTo(RouteDecision.SOIL_CALCULATION);
        assertThat(routeFor("INVENTORY")).isEqualTo(RouteDecision.INVENTORY);
        assertThat(routeFor("INVENTORY_ACTIVE")).isEqualTo(RouteDecision.INVENTORY);
        assertThat(routeFor("SIMPLE_AGRO")).isEqualTo(RouteDecision.SIMPLE_AGRO);
    }

    @Test
    void classify_everyRouteOfTheEnum_isRecognizedByItsName() {
        for (RouteDecision route : RouteDecision.values()) {
            assertThat(routeFor(route.name(), FlowState.FIELD_ACTIVE)).isEqualTo(route);
        }
    }

    @Test
    void answerWithCaseAndWhitespaceNoise_stillMaps() {
        assertThat(routeFor("  farm \n")).isEqualTo(RouteDecision.FARM);
        assertThat(routeFor("Route: operation")).isEqualTo(RouteDecision.OPERATION);
    }

    @Test
    void answerNamingTwoRoutes_keepsTheFirstOfTheEnumOrder() {
        assertThat(routeFor("SEASON_RESULT or VISIT")).isEqualTo(RouteDecision.VISIT);
    }

    @Test
    void classify_answerNamingTheCalculationRouteAndANeighbour_keepsTheNeighbourWhenItComesFirstInTheEnum() {
        // Desempate pela ordem do enum: a rota nova vem depois das de laudo, operação e safra, e antes do geral.
        assertThat(routeFor("SOIL_CALCULATION or SOIL_ANALYSIS")).isEqualTo(RouteDecision.SOIL_ANALYSIS);
        assertThat(routeFor("SOIL_CALCULATION or SEASON_RESULT")).isEqualTo(RouteDecision.SEASON_RESULT);
        assertThat(routeFor("OPERATION or SOIL_CALCULATION")).isEqualTo(RouteDecision.OPERATION);
    }

    @Test
    void classify_answerNamingTheCalculationRouteAndTheGeneralOne_keepsTheCalculation() {
        assertThat(routeFor("SIMPLE_AGRO or SOIL_CALCULATION")).isEqualTo(RouteDecision.SOIL_CALCULATION);
    }

    @Test
    void classify_answerWithTheCalculationFlowName_mapsToTheCalculationRoute_notToAnotherArea() {
        assertThat(routeFor("SOIL_CALCULATION_ACTIVE")).isEqualTo(RouteDecision.SOIL_CALCULATION);
        assertThat(routeFor("Route: soil_calculation")).isEqualTo(RouteDecision.SOIL_CALCULATION);
    }

    @Test
    void unknownOrEmptyAnswer_fallsBackToSimpleAgro() {
        assertThat(routeFor("banana")).isEqualTo(RouteDecision.SIMPLE_AGRO);
        assertThat(routeFor("")).isEqualTo(RouteDecision.SIMPLE_AGRO);
    }

    @Test
    void classifierFailure_fallsBackToSimpleAgro() {
        CapturingChatModel failing = new CapturingChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                throw new IllegalStateException("boom");
            }
        };

        RouteDecision route = new RouterWorker(ChatClient.create(failing))
                .classify("mensagem", FlowState.NONE, FlowState.NONE, null).block();

        assertThat(route).isEqualTo(RouteDecision.SIMPLE_AGRO);
    }

    @Test
    void theClassifierSeesTheActiveFlowAndTheMessage() {
        CapturingChatModel model = new CapturingChatModel("FARM");

        new RouterWorker(ChatClient.create(model)).classify("a Esperança, em Sorriso", FlowState.FARM_ACTIVE, FlowState.NONE, null)
                .block();

        List<Prompt> prompts = model.prompts();
        assertThat(prompts).hasSize(1);
        assertThat(prompts.get(0).getUserMessage().getText())
                .isEqualTo("Current Flow: FARM_ACTIVE\nUser Message: a Esperança, em Sorriso");
    }

    @Test
    void noActiveFlow_isSentAsNone() {
        CapturingChatModel model = new CapturingChatModel("SIMPLE_AGRO");

        new RouterWorker(ChatClient.create(model)).classify("oi", null, FlowState.NONE, null).block();

        assertThat(model.prompts().get(0).getUserMessage().getText()).startsWith("Current Flow: NONE\n");
    }

    @Test
    void afterARefusal_theClassifierIsToldWhichCategoryRefused() {
        CapturingChatModel model = new CapturingChatModel("OPERATION");

        RouteDecision route = new RouterWorker(ChatClient.create(model))
                .classify("agende uma visita amanhã", FlowState.NONE, FlowState.NONE, RouteDecision.VISIT).block();

        assertThat(route).isEqualTo(RouteDecision.OPERATION);
        assertThat(model.prompts().get(0).getUserMessage().getText()).isEqualTo(
                "Current Flow: NONE\nExcluded Category: VISIT\nUser Message: agende uma visita amanhã");
    }

    private static RouteDecision routeFor(String modelAnswer, FlowState suspendedFlow) {
        return new RouterWorker(ChatClient.create(new CapturingChatModel(modelAnswer)))
                .classify("mensagem", FlowState.NONE, suspendedFlow, null).block();
    }

    @Test
    void classify_resumeAnswerWithASuspendedTask_mapsToResume() {
        assertThat(routeFor("RESUME", FlowState.FIELD_ACTIVE)).isEqualTo(RouteDecision.RESUME);
        assertThat(routeFor("  resume \n", FlowState.FIELD_ACTIVE)).isEqualTo(RouteDecision.RESUME);
    }

    @Test
    void classify_resumeWithoutSuspendedTask_goesToTheGeneralAssistant() {
        assertThat(routeFor("RESUME", FlowState.NONE)).isEqualTo(RouteDecision.SIMPLE_AGRO);
        assertThat(routeFor("RESUME", null)).isEqualTo(RouteDecision.SIMPLE_AGRO);
    }

    @Test
    void classify_resumeWithoutSuspendedTask_keepsTheOtherRoutes() {
        assertThat(routeFor("FARM", FlowState.NONE)).isEqualTo(RouteDecision.FARM);
    }

    @Test
    void classify_suspendedTask_isSentInThePrompt() {
        CapturingChatModel model = new CapturingChatModel("RESUME");

        RouteDecision route = new RouterWorker(ChatClient.create(model))
                .classify("volta para o talhão", FlowState.SIMPLE_AGRO_ACTIVE, FlowState.FIELD_ACTIVE, null).block();

        assertThat(route).isEqualTo(RouteDecision.RESUME);
        assertThat(model.prompts().get(0).getUserMessage().getText()).isEqualTo(
                "Current Flow: SIMPLE_AGRO_ACTIVE\nSuspended Task: FIELD_ACTIVE\nUser Message: volta para o talhão");
    }

    @Test
    void classify_noSuspendedTask_omitsItFromThePrompt() {
        CapturingChatModel model = new CapturingChatModel("FARM");

        new RouterWorker(ChatClient.create(model)).classify("oi", FlowState.NONE, FlowState.NONE, null).block();

        assertThat(model.prompts().get(0).getUserMessage().getText()).doesNotContain("Suspended Task");
    }

    /** O texto do sistema que o classificador de produção recebe (o prompt do AiConfig, sem modelo pago). */
    private static String routerSystemPrompt() {
        return RouterPromptFixtures.routerSystemPrompt(RouterPromptFixtures.productionGuides());
    }

    @Test
    void classify_dataOnlyMessageWithASuspendedTask_reachesTheClassifierWithBothFlows() {
        CapturingChatModel model = new CapturingChatModel("RESUME");

        RouteDecision route = new RouterWorker(ChatClient.create(model))
                .classify("12 hectares", FlowState.SIMPLE_AGRO_ACTIVE, FlowState.FIELD_ACTIVE, null).block();

        assertThat(route).isEqualTo(RouteDecision.RESUME);
        assertThat(model.prompts().get(0).getUserMessage().getText()).isEqualTo(
                "Current Flow: SIMPLE_AGRO_ACTIVE\nSuspended Task: FIELD_ACTIVE\nUser Message: 12 hectares");
    }

    @Test
    void classify_dataOnlyMessageInsideAnActiveCollection_isMappedToTheCollectionRoute() {
        CapturingChatModel model = new CapturingChatModel("FIELD");

        RouteDecision route = new RouterWorker(ChatClient.create(model))
                .classify("12 hectares", FlowState.FIELD_ACTIVE, FlowState.FIELD_ACTIVE, null).block();

        assertThat(route).isEqualTo(RouteDecision.FIELD);
        assertThat(model.prompts().get(0).getUserMessage().getText()).isEqualTo(
                "Current Flow: FIELD_ACTIVE\nSuspended Task: FIELD_ACTIVE\nUser Message: 12 hectares");
    }

    @Test
    void routerSystemPrompt_dataOnlyMessage_resumesOnlyOutsideAnActiveCollection() {
        String prompt = routerSystemPrompt();

        assertThat(prompt).contains("ONLY when Current Flow is not an active collection");
        assertThat(prompt).contains("belongs to that CURRENT collection, even if the suspended task is of the same kind");
        assertThat(prompt).contains("RESUME then needs an explicit request to go back");
        assertThat(prompt).doesNotContain("It makes RESUME possible even when Current Flow is a collection");
    }

    @Test
    void classify_aNewRequestOfTheSameKind_isStillMappedToItsRouteNotToResume() {
        assertThat(routeFor("FIELD")).isEqualTo(RouteDecision.FIELD);
        assertThat(routeFor("FIELD_ACTIVE")).isEqualTo(RouteDecision.FIELD);
    }

    @Test
    void routerSystemPrompt_resumeRule_coversBothTheGoBackRequestAndTheBareMissingData() {
        String prompt = routerSystemPrompt();

        assertThat(prompt).contains("RESUME: ONLY when the input has a \"Suspended Task: [STATE]\" line");
        assertThat(prompt).contains("asks to go back to that unfinished task");
        assertThat(prompt).contains("ONLY the data that task still needs");
        assertThat(prompt).contains("\"12 hectares\"");
    }

    @Test
    void routerSystemPrompt_collectionFlows_areListedInBothPlaces() {
        String prompt = routerSystemPrompt();
        String flows = SuspendedTask.COLLECTION_FLOWS.stream().map(Enum::name).collect(Collectors.joining(", "));

        assertThat(prompt).contains("If [STATE] is " + flows + ", or SEASON_ACTIVE, or SOIL_CALCULATION_ACTIVE, or INVENTORY_ACTIVE:");
        assertThat(prompt).contains("active collection (" + flows + "), a message that only supplies data");
    }

    @Test
    void routerSystemPrompt_aNewRequestOfTheSameKind_isNotAResume() {
        String prompt = routerSystemPrompt();

        assertThat(prompt).contains("A NEW request of the same kind (\"cadastre outro talhão\") is NOT a resume");
        assertThat(prompt).contains("Without a \"Suspended Task\" line, NEVER answer RESUME");
    }

    @Test
    void routerSystemPrompt_describesTheCalculationRouteWithItsFieldBasedExamples() {
        String prompt = routerSystemPrompt();

        assertThat(prompt).contains("- SOIL_CALCULATION:");
        assertThat(prompt).contains("\"quanto calcário o talhão 2 precisa\"");
        assertThat(prompt).contains("\"preciso de gesso no talhão 2\"");
        assertThat(prompt).contains("\"posso plantar soja dia 10/10 no talhão 1\"");
    }

    @Test
    void routerSystemPrompt_boundaryWithSoilAnalysis_readingTheReportIsNotCalculating() {
        String prompt = routerSystemPrompt();

        assertThat(prompt).contains("\"extraia a análise 2\" or \"quais análises o talhão 1 tem\" is SOIL_ANALYSIS");
        assertThat(prompt).contains("\"interprete a análise do talhão 1\" is SOIL_CALCULATION");
    }

    @Test
    void routerSystemPrompt_boundaryWithSeasonResult_expectedYieldIsNotTheSeasonResult() {
        String prompt = routerSystemPrompt();

        assertThat(prompt).contains("\"adubação para 60 sacas por hectare no talhão 1\" is SOIL_CALCULATION");
        assertThat(prompt).contains("\"quanto produzi no talhão 1\" or \"deu lucro na safra do talhão 1\" is SEASON_RESULT");
    }

    @Test
    void routerSystemPrompt_boundaryWithOperation_askingHowMuchIsNotSchedulingTheWork() {
        String prompt = routerSystemPrompt();

        assertThat(prompt).contains("\"quanto calcário aplicar no talhão 2\" is SOIL_CALCULATION");
        assertThat(prompt).contains("\"agende a calagem do talhão 2 para sexta\" is OPERATION");
        assertThat(prompt).contains("\"agende o plantio para 10/10\" is OPERATION");
    }

    @Test
    void routerSystemPrompt_boundaryWithSimpleAgro_aQuestionWithoutAFieldIsGeneralAgronomy() {
        String prompt = routerSystemPrompt();

        assertThat(prompt).contains("\"o que é calagem\" or \"qual a melhor época de plantar soja\" is SIMPLE_AGRO");
    }

    @Test
    void routerSystemPrompt_calculationFlow_behavesLikeTheSeasonFlow_notLikeACollection() {
        String prompt = routerSystemPrompt();

        assertThat(prompt).contains("(NONE, SIMPLE_AGRO_ACTIVE, SEASON_ACTIVE, SOIL_CALCULATION_ACTIVE, INVENTORY_ACTIVE)");
        assertThat(prompt).contains("Current Flow SOIL_CALCULATION_ACTIVE + \"agende a calagem para amanhã\" -> OPERATION");
        assertThat(prompt).contains("Current Flow OPERATION_ACTIVE + \"quanto calcário o talhão 2 precisa?\" -> SOIL_CALCULATION");
    }
}
