package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.UserMessage;

import com.safralogic.backend.modules.ai.application.port.Specialist;
import com.safralogic.backend.modules.ai.application.task.CollectedItem;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;
import com.safralogic.backend.modules.ai.infrastructure.agent.memory.ChatMemoryConversationNotes;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * O retrato da tarefa retomada tem de sobreviver aos turnos seguintes: ele é gravado na memória da conversa como
 * mensagem do assistente, antes da fala da pessoa. A memória é a de verdade (janela de 20 sobre um repositório
 * em memória) e o adaptador é o real; só o especialista é falso, e ele anota o que a memória tinha quando o
 * chamaram, como o advisor do modelo leria.
 */
class ResumeNoteMemoryTest {

    private static final String USER = "u1";

    private final SuspendedTask fieldTask = new SuspendedTask(FlowState.FIELD_ACTIVE, RouteDecision.FIELD,
            "Cadastro do talhão Boa Vista", List.of(new CollectedItem("Fazenda", "Esperança")), List.of("Área"));

    private ChatMemory memory;
    private SuspendedTaskService suspended;
    private FlowStateService flowStateService;
    private SpecialistDispatcher dispatcher;
    private SuspendResumeCycle cycle;
    private final List<List<Message>> seenAtCall = new ArrayList<>();

    /** Especialista de coleta falso: lê a janela da memória ao ser chamado e grava a troca, como o advisor faz. */
    private final class MemoryProbe implements Specialist {
        @Override
        public RouteDecision route() {
            return RouteDecision.FIELD;
        }

        @Override
        public FlowState flow() {
            return FlowState.FIELD_ACTIVE;
        }

        @Override
        public Flux<String> answer(String message, String userId) {
            seenAtCall.add(memory.get(userId));
            memory.add(userId, new UserMessage(message));
            memory.add(userId, new AssistantMessage("resposta"));
            return Flux.just("resposta");
        }
    }

    @BeforeEach
    void setUp() {
        memory = MessageWindowChatMemory.builder().chatMemoryRepository(new InMemoryChatMemoryRepository())
                .maxMessages(20).build();
        suspended = mock(SuspendedTaskService.class);
        flowStateService = mock(FlowStateService.class);
        when(suspended.take(USER)).thenReturn(Optional.of(fieldTask));
        when(suspended.suspendIfPending(any(), any(),
                any())).thenReturn(Mono.empty());
        when(flowStateService.getFlow(USER)).thenReturn(FlowState.NONE);
        RefusalHandback handback = new RefusalHandback((conversationId, marker) -> {
        });
        dispatcher = new SpecialistDispatcher(List.of(new MemoryProbe(), simpleAgro()), flowStateService, handback,
                new ChatMemoryConversationNotes(memory));
        cycle = new SuspendResumeCycle(suspended, flowStateService, dispatcher);
    }

    private Specialist simpleAgro() {
        return new Specialist() {
            @Override
            public RouteDecision route() {
                return RouteDecision.SIMPLE_AGRO;
            }

            @Override
            public FlowState flow() {
                return FlowState.SIMPLE_AGRO_ACTIVE;
            }

            @Override
            public Flux<String> answer(String message, String userId) {
                return Flux.just("geral");
            }
        };
    }

    private void drift(int messages) {
        for (int i = 0; i < messages; i++) {
            memory.add(USER, i % 2 == 0 ? new UserMessage("desvio " + i) : new AssistantMessage("resposta " + i));
        }
    }

    @Test
    void resumeTask_withTheSnapshot_hasTheNoteInMemoryBeforeThePersonsMessage() {
        cycle.resumeTask(USER, "12 hectares").collectList().block();

        List<Message> atCall = seenAtCall.get(0);
        assertThat(atCall).hasSize(1);
        assertThat(atCall.get(0).getText()).isEqualTo(ResumeContext.memoryNote(fieldTask));
        assertThat(memory.get(USER)).extracting(Message::getMessageType)
                .containsExactly(MessageType.ASSISTANT, MessageType.USER, MessageType.ASSISTANT);
        assertThat(memory.get(USER).get(1).getText()).isEqualTo("12 hectares");
    }

    @Test
    void answer_secondTurnAfterMoreThanTwentyMessagesOfDetour_stillHasTheNoteInTheWindow() {
        drift(25);
        cycle.resumeTask(USER, null).collectList().block();

        dispatcher.answer(RouteDecision.FIELD, "a área é 12 hectares", USER, () -> Flux.just("x"))
                .collectList().block();

        assertThat(seenAtCall).hasSize(2);
        assertThat(seenAtCall.get(1)).extracting(Message::getText).contains(ResumeContext.memoryNote(fieldTask));
        assertThat(seenAtCall.get(1)).hasSizeLessThanOrEqualTo(20);
    }

    @Test
    void resumeTask_withTheSnapshot_writesTheNoteAsAnAssistantMessageNeverAsTheUsers() {
        cycle.resumeTask(USER, null).collectList().block();

        Message note = memory.get(USER).get(0);
        assertThat(note).isInstanceOf(AssistantMessage.class).isNotInstanceOf(UserMessage.class);
        assertThat(note.getMessageType()).isEqualTo(MessageType.ASSISTANT);
        assertThat(memory.get(USER)).filteredOn(m -> m.getMessageType() == MessageType.USER)
                .extracting(Message::getText).noneMatch(text -> text.contains("suspended_task"));
    }

    @Test
    void answer_withoutANote_writesNothingBeforeTheSpecialistRuns() {
        dispatcher.answer(RouteDecision.FIELD, "oi", USER, () -> Flux.just("x")).collectList().block();

        assertThat(seenAtCall.get(0)).isEmpty();
    }

    /** O fluxo atual é o do geral e há tarefa de talhão em espera: o pedido novo do mesmo tipo é tarefa nova. */
    private void onHoldFieldTaskWhileIn(FlowState current) {
        when(suspended.peek(USER)).thenReturn(Optional.of(fieldTask));
        when(flowStateService.getFlow(USER)).thenReturn(current);
    }

    private List<String> assistantNotes() {
        return memory.get(USER).stream().filter(m -> m.getMessageType() == MessageType.ASSISTANT)
                .map(Message::getText).toList();
    }

    @Test
    void routedAnswer_sameTypeAsTheTaskOnHoldFromAnotherFlow_writesTheNewTaskNoteBeforeTheSpeech() {
        onHoldFieldTaskWhileIn(FlowState.SIMPLE_AGRO_ACTIVE);

        cycle.answerRouted(USER, FlowState.SIMPLE_AGRO_ACTIVE, RouteDecision.FIELD, "cadastre outro talhão",
                () -> Flux.just("x")).collectList().block();

        assertThat(seenAtCall.get(0)).extracting(Message::getText).containsExactly(ResumeContext.newTaskNote(fieldTask));
        assertThat(seenAtCall.get(0).get(0)).isInstanceOf(AssistantMessage.class);
    }

    @Test
    void routedAnswer_resumeDecision_neverWritesTheNewTaskNote() {
        onHoldFieldTaskWhileIn(FlowState.SIMPLE_AGRO_ACTIVE);

        cycle.resumeTask(USER, "12 hectares").collectList().block();

        assertThat(assistantNotes()).doesNotContain(ResumeContext.newTaskNote(fieldTask));
    }

    @Test
    void routedAnswer_otherRouteThanTheTaskOnHold_writesNothing() {
        onHoldFieldTaskWhileIn(FlowState.SIMPLE_AGRO_ACTIVE);

        cycle.answerRouted(USER, FlowState.SIMPLE_AGRO_ACTIVE, RouteDecision.OPERATION, "registre uma colheita",
                () -> Flux.just("x")).collectList().block();

        assertThat(memory.get(USER)).extracting(Message::getText).doesNotContain(ResumeContext.newTaskNote(fieldTask));
    }

    @Test
    void routedAnswer_secondTurnAlreadyInTheNewTasksFlow_doesNotWriteTheNoteAgain() {
        onHoldFieldTaskWhileIn(FlowState.SIMPLE_AGRO_ACTIVE);
        cycle.answerRouted(USER, FlowState.SIMPLE_AGRO_ACTIVE, RouteDecision.FIELD, "cadastre outro talhão",
                () -> Flux.just("x")).collectList().block();

        cycle.answerRouted(USER, FlowState.FIELD_ACTIVE, RouteDecision.FIELD, "chamado Teste Novo",
                () -> Flux.just("x")).collectList().block();

        assertThat(assistantNotes()).filteredOn(ResumeContext.newTaskNote(fieldTask)::equals).hasSize(1);
    }
}
