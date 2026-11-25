package com.safralogic.backend.modules.ai.infrastructure.agent.worker;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.List;
import java.util.function.BiFunction;
import java.util.stream.Stream;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.prompt.Prompt;

import com.safralogic.backend.modules.ai.application.port.Specialist;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.memory.CaffeineChatMemoryRepository;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.CapturingChatModel;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.OperationWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.SoilAnalysisWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.FarmWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.FieldWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.ProducerWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.visit.VisitWorker;

/**
 * Os especialistas de coleta recebem o retrato da tarefa retomada como contexto de sistema: ele não chega como
 * fala da pessoa nem fica guardado na memória como se ela o tivesse dito. O modelo é um dublê (nenhuma chamada paga).
 */
class WorkerSystemContextTest {

    private static final String CONTEXT = "A suspended task is being resumed.\n<suspended_task>\n"
            + "Task: Cadastro do talhão {x}\nMissing: Área\n</suspended_task>";

    private static final BiFunction<ChatClient, ToolCallEventBus, Specialist> PRODUCER = ProducerWorker::new;
    private static final BiFunction<ChatClient, ToolCallEventBus, Specialist> FARM = FarmWorker::new;
    private static final BiFunction<ChatClient, ToolCallEventBus, Specialist> FIELD = FieldWorker::new;
    private static final BiFunction<ChatClient, ToolCallEventBus, Specialist> OPERATION = (client,
            bus) -> new OperationWorker(client, bus, Clock.systemUTC());
    private static final BiFunction<ChatClient, ToolCallEventBus, Specialist> SOIL = SoilAnalysisWorker::new;
    private static final BiFunction<ChatClient, ToolCallEventBus, Specialist> VISIT = (client,
            bus) -> new VisitWorker(client, bus, Clock.systemUTC());

    static Stream<Named<BiFunction<ChatClient, ToolCallEventBus, Specialist>>> collectionWorkers() {
        return Stream.of(Named.of("ProducerWorker", PRODUCER), Named.of("FarmWorker", FARM),
                Named.of("FieldWorker", FIELD), Named.of("OperationWorker", OPERATION),
                Named.of("SoilAnalysisWorker", SOIL), Named.of("VisitWorker", VISIT));
    }

    private final CaffeineChatMemoryRepository repository = new CaffeineChatMemoryRepository();

    private ChatClient clientWithMemory(CapturingChatModel model) {
        MessageWindowChatMemory memory = MessageWindowChatMemory.builder().chatMemoryRepository(repository).build();
        return ChatClient.builder(model).defaultAdvisors(MessageChatMemoryAdvisor.builder(memory).build()).build();
    }

    @ParameterizedTest
    @MethodSource("collectionWorkers")
    void answer_withSystemContext_putsItInTheSystemTurnAndKeepsTheUserTurnToThePersonsWords(
            BiFunction<ChatClient, ToolCallEventBus, Specialist> factory) {
        CapturingChatModel model = new CapturingChatModel("Qual a área?");

        factory.apply(clientWithMemory(model), new ToolCallEventBus()).answer("12 hectares", "u1", CONTEXT)
                .collectList().block();

        Prompt prompt = model.prompts().get(0);
        assertThat(prompt.getSystemMessage().getText()).contains(CONTEXT);
        assertThat(prompt.getUserMessage().getText()).isEqualTo("12 hectares");
    }

    @ParameterizedTest
    @MethodSource("collectionWorkers")
    void answer_withSystemContext_doesNotSaveTheSnapshotInTheConversationMemory(
            BiFunction<ChatClient, ToolCallEventBus, Specialist> factory) {
        CapturingChatModel model = new CapturingChatModel("Qual a área?");

        factory.apply(clientWithMemory(model), new ToolCallEventBus()).answer("12 hectares", "u1", CONTEXT)
                .collectList().block();

        List<Message> saved = repository.findByConversationId("u1");
        assertThat(saved).extracting(Message::getText).contains("12 hectares");
        assertThat(saved).extracting(Message::getText).noneMatch(text -> text.contains("suspended_task")
                || text.contains("Cadastro do talhão"));
    }

    @ParameterizedTest
    @MethodSource("collectionWorkers")
    void answer_withoutSystemContext_sendsTheSameSystemPromptAsBefore(
            BiFunction<ChatClient, ToolCallEventBus, Specialist> factory) {
        CapturingChatModel model = new CapturingChatModel("ok");
        Specialist worker = factory.apply(ChatClient.create(model), new ToolCallEventBus());

        worker.answer("oi", "u1").collectList().block();
        worker.answer("oi", "u1", null).collectList().block();

        assertThat(model.prompts().get(1).getSystemMessage().getText())
                .isEqualTo(model.prompts().get(0).getSystemMessage().getText());
        assertThat(model.prompts().get(0).getSystemMessage().getText()).doesNotContain("suspended_task");
    }
}
