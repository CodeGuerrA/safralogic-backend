package com.safralogic.backend.modules.ai.infrastructure.agent.worker;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;

import com.safralogic.backend.modules.ai.application.worker.core.NotDoneHere;
import com.safralogic.backend.modules.ai.application.worker.core.OutOfScope;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.inventory.InventoryWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.OperationWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.SoilAnalysisWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.FarmWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.FieldWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.ProducerWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.season.SeasonWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation.SoilCalculationWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.visit.VisitWorker;

import reactor.core.publisher.Flux;

/**
 * Pergunta com duas partes ("minhas fazendas e talhões") que cai num especialista com ferramenta para só uma delas:
 * ele responde a parte que tem e nunca escreve recusa na outra. O texto exato da regra é o que o modelo lê, então o
 * que se prende aqui é o comportamento exigido, em cada especialista que usa a regra.
 */
class OutOfScopePartsPromptTest {

    private final ToolCallEventBus bus = new ToolCallEventBus();

    private static final class SystemPromptCapture implements ChatModel {
        private String systemText;

        @Override
        public ChatResponse call(Prompt prompt) {
            throw new UnsupportedOperationException("o worker de chat usa stream");
        }

        @Override
        public ChatOptions getOptions() {
            return ToolCallingChatOptions.builder().build();
        }

        @Override
        public Flux<ChatResponse> stream(Prompt prompt) {
            systemText = prompt.getSystemMessage().getText();
            return Flux.just(new ChatResponse(List.of(new Generation(new AssistantMessage("ok")))));
        }
    }

    private final Map<String, Function<ChatClient, Flux<String>>> everyToolSpecialist = Map.of(
            "farm", client -> new FarmWorker(client, bus).answer("liste", "u1"),
            "field", client -> new FieldWorker(client, bus).answer("liste", "u1"),
            "producer", client -> new ProducerWorker(client, bus).answer("liste", "u1"),
            "operation", client -> new OperationWorker(client, bus, Clock.systemUTC()).answer("liste", "u1"),
            "visit", client -> new VisitWorker(client, bus, Clock.systemUTC()).answer("liste", "u1"),
            "soilAnalysis", client -> new SoilAnalysisWorker(client, bus, (conversationId, question, shownText) -> { }).answer("liste", "u1"),
            "season", client -> new SeasonWorker(client, bus, (conversationId, question, shownText) -> { }).answer("resultado", "u1"),
            "inventory", client -> new InventoryWorker(client, bus).answer("liste", "u1"),
            "soilCalculation", client -> new SoilCalculationWorker(client, bus, (conversationId, question, shownText) -> { }, Clock.systemUTC()).answer("calcule", "u1"));

    @Test
    void everyToolSpecialist_withAPartWithoutTool_answersTheOtherPartsAndNeverWritesARefusal() {
        everyToolSpecialist.forEach((name, worker) -> {
            SystemPromptCapture model = new SystemPromptCapture();
            worker.apply(ChatClient.create(model)).collectList().block();

            assertThat(model.systemText).as(name)
                    .contains("call the tools for the parts you have a tool for and answer those parts")
                    .contains("NEVER write a refusal, an apology")
                    .contains("fora do meu escopo")
                    .contains("entre em contato com o especialista")
                    .contains("exactly " + OutOfScope.MARKER);
        });
    }

    /** 27/11: "As informações dos talhões estão disponíveis com o especialista responsável" saiu na tela. */
    @Test
    void rule_partWithoutTool_neverAnnouncesThatThePartWasPassedOn() {
        assertThat(OutOfScope.RULE)
                .contains("never say that the part was passed on")
                .contains("encaminhei")
                .contains("especialista responsável");
    }

    /** "Minhas fazendas e os meus talhões": os dois especialistas têm as duas consultas e respondem sem repasse. */
    @Test
    void farmAndFieldSpecialists_farmsAndFieldsInOneQuestion_answerBothPartsWithoutPassingItOn() {
        SystemPromptCapture farmModel = new SystemPromptCapture();
        new FarmWorker(ChatClient.create(farmModel), bus).answer("liste", "u1").collectList().block();
        SystemPromptCapture fieldModel = new SystemPromptCapture();
        new FieldWorker(ChatClient.create(fieldModel), bus).answer("liste", "u1").collectList().block();

        assertThat(farmModel.systemText).contains("listFields for each farm whose field count is above zero");
        assertThat(fieldModel.systemText).contains("call getFarms, then call listFields for each farm");
        assertThat(farmModel.systemText).contains("Never pass this request on.");
        assertThat(fieldModel.systemText).contains("Never pass this request on.");
    }

    @Test
    void rule_partWithoutTool_endsTheReplyWithTheMarkerSoTheServerPassesTheRest() {
        assertThat(OutOfScope.RULE).contains("end your reply with " + OutOfScope.MARKER);
    }

    /**
     * 07/12: "apague o talhão Guerra" saiu como "entre em contato com o suporte da SafraLogic". O especialista
     * escreveu a recusa antes da marca, o servidor a tomou por resposta parcial e o assistente geral, que aponta a
     * tela, nunca entrou. Ação que só se faz no portal é respondida ali mesmo, com a tela do catálogo.
     */
    @Test
    void everyToolSpecialist_portalOnlyAction_pointsToTheScreenOfTheCatalog_neverToSupport() {
        everyToolSpecialist.forEach((name, worker) -> {
            SystemPromptCapture model = new SystemPromptCapture();
            worker.apply(ChatClient.create(model)).collectList().block();

            assertThat(model.systemText).as(name)
                    .contains(NotDoneHere.asList())
                    .contains("Isso eu não faço pelo chat.")
                    .contains("Never send the person to support (\"suporte\")");
        });
    }
}
