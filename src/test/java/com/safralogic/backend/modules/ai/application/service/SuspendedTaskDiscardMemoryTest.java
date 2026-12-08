package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionService;

import com.safralogic.backend.modules.ai.application.port.Specialist;
import com.safralogic.backend.modules.ai.application.port.SuspendedTaskNotice;
import com.safralogic.backend.modules.ai.application.port.TaskSnapshotter;
import com.safralogic.backend.modules.ai.application.task.CollectedItem;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.model.ActionResult;
import com.safralogic.backend.modules.ai.domain.model.PendingAction;
import com.safralogic.backend.modules.ai.infrastructure.agent.memory.SessionConversationMemoryAdapter;
import com.safralogic.backend.modules.ai.infrastructure.store.CaffeinePendingActionStore;
import com.safralogic.backend.modules.ai.infrastructure.store.CaffeineSuspendedTaskStore;

/**
 * O "Descartar" do cartão da tarefa em espera. Defeito B (07/12): a pessoa descartou o cadastro de produtor em espera
 * e o assistente voltou a ele, porque a memória dos especialistas (dividida entre eles) guardava a coleta inteira e
 * nada dizia que ela foi descartada; o retrato de uma troca de assunto seguinte também lia a coleta como aberta.
 * Defeito C: o descarte não pode alcançar a tarefa atual, nem o fluxo dela, nem o cartão de Confirmar dela.
 * Memória, cofres e fluxo são os reais; só os especialistas são falsos.
 */
class SuspendedTaskDiscardMemoryTest {

    private static final String USER = "u1";

    private final SuspendedTask producerTask = new SuspendedTask(FlowState.REGISTRATION_ACTIVE,
            RouteDecision.PRODUCER, "cadastro do produtor Ana", List.of(new CollectedItem("Nome", "Ana")),
            List.of("E-mail", "WhatsApp"));

    private SessionService memory;
    private CaffeineSuspendedTaskStore suspendedStore;
    private CaffeinePendingActionStore pendingStore;
    private FlowStateService flowStateService;
    private SuspendResumeCycle cycle;

    private static Specialist specialist(RouteDecision route, String conversationPrefix) {
        return new Specialist() {
            @Override
            public RouteDecision route() {
                return route;
            }

            @Override
            public reactor.core.publisher.Flux<String> answer(String message, String userId) {
                return reactor.core.publisher.Flux.just("ok");
            }

            @Override
            public String conversationId(String userId) {
                return conversationPrefix + userId;
            }
        };
    }

    @BeforeEach
    void setUp() {
        memory = DefaultSessionService.builder().sessionRepository(InMemorySessionRepository.builder().build()).build();
        suspendedStore = new CaffeineSuspendedTaskStore();
        pendingStore = new CaffeinePendingActionStore();
        flowStateService = new FlowStateService();
        SuspendedTaskService suspended = new SuspendedTaskService(mock(TaskSnapshotter.class), suspendedStore,
                pendingStore, mock(SuspendedTaskNotice.class));
        SpecialistDispatcher dispatcher = new SpecialistDispatcher(
                List.of(specialist(RouteDecision.PRODUCER, ""), specialist(RouteDecision.FARM, ""),
                        specialist(RouteDecision.SIMPLE_AGRO, "SIMPLE_AGRO_")),
                flowStateService, new RefusalHandback((conversationId, question) -> {
                }), new SessionConversationMemoryAdapter(memory));
        cycle = new SuspendResumeCycle(suspended, flowStateService, dispatcher);
    }

    private List<String> notesOf(String conversationId) {
        return memory.findById(conversationId) == null ? List.of()
                : memory.getMessages(conversationId).stream().filter(AssistantMessage.class::isInstance)
                        .map(Message::getText).toList();
    }

    @Test
    void discard_leavesANoteInTheConversationOfTheTasksSpecialist_namingTheTask_andNotToResumeIt() {
        suspendedStore.put(USER, producerTask);

        cycle.discard(USER);

        assertThat(notesOf(USER)).singleElement().asString()
                .startsWith("[Cartão]")
                .contains("descartou")
                .contains("cadastro do produtor Ana")
                .contains("Não retome nem ofereça")
                .contains("a menos que ela peça");
        assertThat(notesOf("SIMPLE_AGRO_" + USER)).isEmpty();
        assertThat(suspendedStore.find(USER)).isEmpty();
    }

    @Test
    void discard_theNoteSaysOnlyThatTaskWasDiscarded_andTheCurrentTaskGoesOn() {
        suspendedStore.put(USER, producerTask);

        cycle.discard(USER);

        assertThat(notesOf(USER).get(0)).contains("Vale só para essa tarefa").contains("continua");
    }

    /** Defeito C: a pessoa está cadastrando uma fazenda, com o cartão de Confirmar dela aberto, e descarta o produtor. */
    @Test
    void discard_keepsTheCurrentTask_itsFlowAndItsConfirmCard() {
        suspendedStore.put(USER, producerTask);
        flowStateService.setFlow(USER, FlowState.FARM_ACTIVE);
        PendingAction farmCard = PendingAction.proposal(USER, USER, ActionType.CREATE, List.of("Fazenda: Boa Vista"),
                null, () -> ActionResult.saved("ok", null), Instant.now(), PendingAction.VALIDITY);
        pendingStore.save(farmCard);

        cycle.discard(USER);

        assertThat(flowStateService.getFlow(USER)).isEqualTo(FlowState.FARM_ACTIVE);
        assertThat(pendingStore.findIfOwner(farmCard.id(), USER, farmCard.kind())).isPresent();
        assertThat(notesOf(USER).get(0)).doesNotContain("Boa Vista");
    }

    @Test
    void discard_withoutATaskOnHold_writesNoNote() {
        cycle.discard(USER);

        assertThat(notesOf(USER)).isEmpty();
    }
}
