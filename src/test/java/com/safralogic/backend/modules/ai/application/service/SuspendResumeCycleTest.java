package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.safralogic.backend.modules.ai.application.port.Specialist;
import com.safralogic.backend.modules.ai.application.task.CollectedItem;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * O ciclo de pôr a coleta em espera e retomá-la, sem o roteamento do chat. Os especialistas são falsos que anotam
 * a ordem das chamadas; o cofre e o cartão ficam atrás do {@link SuspendedTaskService} dublê.
 */
class SuspendResumeCycleTest {

    private static final String EXPIRED = "Essa tarefa expirou. Me diga de novo o que quer fazer.";

    private final List<String> log = new ArrayList<>();
    private FlowStateService flowStateService;
    private SuspendedTaskService suspended;
    private SuspendResumeCycle cycle;

    private final SuspendedTask fieldTask = new SuspendedTask(FlowState.FIELD_ACTIVE, RouteDecision.FIELD,
            "Cadastro do talhão Boa Vista", List.of(new CollectedItem("Fazenda", "Esperança")), List.of("Área"));

    private final class Fake implements Specialist {
        private final RouteDecision route;
        private final FlowState flow;
        private final boolean refuses;
        private final List<String> messages = new ArrayList<>();
        private final List<String> contexts = new ArrayList<>();

        Fake(RouteDecision route, FlowState flow, boolean refuses) {
            this.route = route;
            this.flow = flow;
            this.refuses = refuses;
        }

        @Override
        public RouteDecision route() {
            return route;
        }

        @Override
        public FlowState flow() {
            return flow;
        }

        @Override
        public Flux<String> answer(String message, String userId, String systemContext) {
            contexts.add(systemContext);
            return answer(message, userId);
        }

        @Override
        public Flux<String> answer(String message, String userId) {
            log.add("answer:" + route);
            messages.add(message);
            return Flux.just(refuses ? "[[FORA_DO_ESCOPO]]" : route.name().toLowerCase());
        }
    }

    private Fake field;
    private Fake visit;

    @BeforeEach
    void setUp() {
        flowStateService = mock(FlowStateService.class);
        suspended = mock(SuspendedTaskService.class);
        when(suspended.suspendIfPending(any(), any(), any()))
                .thenAnswer(call -> Mono.fromRunnable(() -> log.add("suspend:" + call.getArgument(1))));
        when(suspended.peek(any())).thenReturn(Optional.empty());
        field = new Fake(RouteDecision.FIELD, FlowState.FIELD_ACTIVE, false);
        visit = new Fake(RouteDecision.VISIT, FlowState.VISIT_ACTIVE, false);
        useSpecialists(field, visit, new Fake(RouteDecision.SIMPLE_AGRO, FlowState.SIMPLE_AGRO_ACTIVE, false));
    }

    private void useSpecialists(Specialist... specialists) {
        RefusalHandback handback = new RefusalHandback((conversationId, marker) -> {
        });
        SpecialistDispatcher dispatcher = new SpecialistDispatcher(List.of(specialists), flowStateService, handback);
        cycle = new SuspendResumeCycle(suspended, flowStateService, dispatcher);
    }

    @Test
    void suspendOnRouteChange_routeChangesFromACollection_suspendsTheCollectionTheyLeft() {
        cycle.suspendOnRouteChange("u1", FlowState.FIELD_ACTIVE, RouteDecision.VISIT).block();

        verify(suspended).suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD);
    }

    @Test
    void suspendOnRouteChange_sameRoute_suspendsNothing() {
        cycle.suspendOnRouteChange("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD).block();

        verify(suspended, never()).suspendIfPending(any(), any(), any());
    }

    @Test
    void suspendOnRouteChange_flowWithoutAnOwner_suspendsNothing() {
        cycle.suspendOnRouteChange("u1", FlowState.NONE, RouteDecision.FIELD).block();

        verify(suspended, never()).suspendIfPending(any(), any(), any());
    }

    @Test
    void suspendIfStillInTheRefusedCollection_startedInTheRefusedRoute_suspendsIt() {
        cycle.suspendIfStillInTheRefusedCollection("u1", FlowState.VISIT_ACTIVE, RouteDecision.VISIT).block();

        verify(suspended).suspendIfPending("u1", FlowState.VISIT_ACTIVE, RouteDecision.VISIT);
    }

    @Test
    void suspendIfStillInTheRefusedCollection_startedInAnotherRoute_suspendsNothing() {
        cycle.suspendIfStillInTheRefusedCollection("u1", FlowState.FIELD_ACTIVE, RouteDecision.VISIT).block();
        cycle.suspendIfStillInTheRefusedCollection("u1", FlowState.NONE, RouteDecision.VISIT).block();

        verify(suspended, never()).suspendIfPending(any(), any(), any());
    }

    @Test
    void resumeTask_noTask_saysExpiredAndTouchesNoSpecialist() {
        when(suspended.take("u1")).thenReturn(Optional.empty());

        assertThat(cycle.resumeTask("u1", null).collectList().block()).containsExactly(EXPIRED);
        assertThat(log).isEmpty();
        verifyNoInteractions(flowStateService);
    }

    @Test
    void resumeTask_task_restoresTheFlowAndHandsTheSnapshotToTheSpecialistAsSystemContext() {
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask));
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.NONE);

        assertThat(cycle.resumeTask("u1", null).collectList().block()).containsExactly("field");

        verify(flowStateService).setFlow("u1", FlowState.FIELD_ACTIVE);
        assertThat(field.contexts).containsExactly(ResumeContext.systemContext(fieldTask));
        assertThat(field.messages).containsExactly(ResumeContext.BUTTON_MESSAGE);
        assertThat(field.messages.get(0)).doesNotContain("Esperança").doesNotContain("Área");
        verify(suspended, never()).suspendIfPending(any(), any(), any());
    }

    @Test
    void resumeTask_otherCollectionOpen_suspendsItBeforeTheSpecialistAnswers() {
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask));
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.VISIT_ACTIVE);

        cycle.resumeTask("u1", null).collectList().block();

        assertThat(log).containsExactly("suspend:VISIT_ACTIVE", "answer:FIELD");
        verify(suspended).suspendIfPending("u1", FlowState.VISIT_ACTIVE, RouteDecision.VISIT);
    }

    @Test
    void resumeTask_sameRouteAsTheOpenCollection_stillSuspendsTheOpenOneAsTheSwap() {
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask));
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.FIELD_ACTIVE);

        cycle.resumeTask("u1", null).collectList().block();

        InOrder order = inOrder(suspended);
        order.verify(suspended).take("u1");
        order.verify(suspended).suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD);
        assertThat(log).containsExactly("suspend:FIELD_ACTIVE", "answer:FIELD");
    }

    @Test
    void resumeTask_calledTwice_theSecondFindsItExpired() {
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask), Optional.empty());
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.NONE);

        assertThat(cycle.resumeTask("u1", null).collectList().block()).containsExactly("field");
        assertThat(cycle.resumeTask("u1", null).collectList().block()).containsExactly(EXPIRED);
        assertThat(field.messages).hasSize(1);
    }

    @Test
    void resumeTask_withWhatThePersonJustSaid_keepsItAloneInTheUserTurn() {
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask));
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.SIMPLE_AGRO_ACTIVE);

        cycle.resumeTask("u1", "12 hectares").collectList().block();

        assertThat(field.messages).containsExactly("12 hectares");
        assertThat(field.contexts).containsExactly(ResumeContext.systemContext(fieldTask));
        assertThat(field.contexts.get(0)).doesNotContain("12 hectares");
    }

    @Test
    void resumeTask_buttonWithoutAMessage_sendsTheFixedResumeRequestAsTheUserTurn() {
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask));
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.NONE);

        cycle.resumeTask("u1", null).collectList().block();

        assertThat(field.messages).containsExactly("Retomar a tarefa em espera.");
    }

    @Test
    void resumeTask_specialistRefuses_answersNobodyAndTheTaskStaysTaken() {
        Fake refusing = new Fake(RouteDecision.FIELD, FlowState.FIELD_ACTIVE, true);
        useSpecialists(refusing, new Fake(RouteDecision.SIMPLE_AGRO, FlowState.SIMPLE_AGRO_ACTIVE, false));
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask), Optional.empty());
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.NONE);

        assertThat(cycle.resumeTask("u1", null).collectList().block())
                .containsExactly(SpecialistDispatcher.NOBODY_ANSWERS);
        assertThat(cycle.resumeTask("u1", null).collectList().block()).containsExactly(EXPIRED);
    }

    @Test
    void suspendedFlow_withATask_isItsFlow_andWithoutOneIsNone() {
        when(suspended.peek("u1")).thenReturn(Optional.of(fieldTask));

        assertThat(cycle.suspendedFlow("u1")).isEqualTo(FlowState.FIELD_ACTIVE);
        assertThat(cycle.suspendedFlow("u2")).isEqualTo(FlowState.NONE);
    }

    @Test
    void discard_forgetsTheTask() {
        cycle.discard("u1");

        verify(suspended).discard("u1");
    }

    @Test
    void notice_isTheEventOfTheStoredTask() {
        when(suspended.notice("u1")).thenReturn(Flux.just("{\"event\":\"suspended_task\"}"));

        assertThat(cycle.notice("u1").collectList().block()).containsExactly("{\"event\":\"suspended_task\"}");
    }
}
