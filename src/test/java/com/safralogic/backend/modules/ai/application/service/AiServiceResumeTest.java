package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.safralogic.backend.modules.ai.application.port.AttachmentReader;
import com.safralogic.backend.modules.ai.application.port.IntentClassifier;
import com.safralogic.backend.modules.ai.application.port.Specialist;
import com.safralogic.backend.modules.ai.application.task.CollectedItem;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Pôr a coleta em espera ao trocar de assunto e retomá-la pelo botão ou pelo texto. Especialistas são falsos
 * que anotam a ordem das chamadas; o cofre e o cartão ficam atrás do {@link SuspendedTaskService} dublê.
 */
class AiServiceResumeTest {

    private static final String THINKING = "{\"event\":\"thinking\"}";
    private static final String DONE = "{\"event\":\"done\"}";
    private static final String CARD = "{\"event\":\"suspended_task\"}";
    private static final String EXPIRED = "Essa tarefa expirou. Me diga de novo o que quer fazer.";

    private final List<String> log = new ArrayList<>();
    private FlowStateService flowStateService;
    private IntentClassifier classifier;
    private AttachmentReader attachmentReader;
    private SuspendedTaskService suspended;
    private AiService service;

    private final SuspendedTask fieldTask = new SuspendedTask(FlowState.FIELD_ACTIVE, RouteDecision.FIELD,
            "Cadastro do talhão Boa Vista", List.of(new CollectedItem("Fazenda", "Esperança")), List.of("Área"));

    private final class Fake implements Specialist {
        private final RouteDecision route;
        private final FlowState flow;
        private final List<String> messages = new ArrayList<>();

        Fake(RouteDecision route, FlowState flow) {
            this.route = route;
            this.flow = flow;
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
        public Flux<String> answer(String message, String userId) {
            log.add("answer:" + route);
            messages.add(message);
            return Flux.just(route.name().toLowerCase());
        }
    }

    private Fake field;
    private Fake farm;
    private Fake visit;
    private Fake simpleAgro;

    @BeforeEach
    void setUp() {
        flowStateService = mock(FlowStateService.class);
        classifier = mock(IntentClassifier.class);
        attachmentReader = mock(AttachmentReader.class);
        suspended = mock(SuspendedTaskService.class);
        when(suspended.suspendIfPending(any(), any(), any()))
                .thenAnswer(call -> Mono.fromRunnable(() -> log.add("suspend:" + call.getArgument(1))));
        when(suspended.notice(any())).thenReturn(Flux.empty());
        when(suspended.peek(any())).thenReturn(Optional.empty());
        field = new Fake(RouteDecision.FIELD, FlowState.FIELD_ACTIVE);
        farm = new Fake(RouteDecision.FARM, FlowState.FARM_ACTIVE);
        visit = new Fake(RouteDecision.VISIT, FlowState.VISIT_ACTIVE);
        simpleAgro = new Fake(RouteDecision.SIMPLE_AGRO, FlowState.SIMPLE_AGRO_ACTIVE);
        service = new AiService(attachmentReader, flowStateService, classifier,
                List.of(field, farm, visit, simpleAgro), new RefusalHandback((conversationId, marker) -> {
                }), suspended);
    }

    private List<String> send(RouteDecision decision, FlowState current) {
        when(flowStateService.getFlow("u1")).thenReturn(current);
        when(classifier.classify("msg", current, FlowState.NONE, null)).thenReturn(Mono.just(decision));
        return service.sendMessage("msg", null, null, "u1").collectList().block();
    }

    private List<String> send(String message, RouteDecision decision, FlowState current, FlowState suspendedFlow) {
        when(flowStateService.getFlow("u1")).thenReturn(current);
        when(classifier.classify(message, current, suspendedFlow, null)).thenReturn(Mono.just(decision));
        return service.sendMessage(message, null, null, "u1").collectList().block();
    }

    @Test
    void routeChangeFromCollectionSuspends() {
        send(RouteDecision.FARM, FlowState.FIELD_ACTIVE);

        verify(suspended).suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD);
        assertThat(log).containsExactly("suspend:FIELD_ACTIVE", "answer:FARM");
    }

    @Test
    void sameRouteDoesNotSuspend() {
        send(RouteDecision.FIELD, FlowState.FIELD_ACTIVE);

        verify(suspended, never()).suspendIfPending(any(), any(), any());
        assertThat(log).containsExactly("answer:FIELD");
    }

    /** Especialista que recusa tudo com o marcador de fora do escopo. */
    private static Specialist refusing(RouteDecision route, FlowState flow) {
        return new Specialist() {
            @Override
            public RouteDecision route() {
                return route;
            }

            @Override
            public FlowState flow() {
                return flow;
            }

            @Override
            public Flux<String> answer(String message, String userId) {
                return Flux.just("[[FORA_DO_ESCOPO]]");
            }
        };
    }

    private void useSpecialists(Specialist... specialists) {
        service = new AiService(attachmentReader, flowStateService, classifier, List.of(specialists),
                new RefusalHandback((conversationId, marker) -> {
                }), suspended);
    }

    @Test
    void handOffSuspendsBeforeClearing() {
        useSpecialists(field, farm, refusing(RouteDecision.VISIT, FlowState.VISIT_ACTIVE), simpleAgro);
        when(classifier.classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.VISIT))
                .thenReturn(Mono.just(RouteDecision.FARM));

        send(RouteDecision.VISIT, FlowState.VISIT_ACTIVE);

        InOrder order = inOrder(suspended, flowStateService);
        order.verify(suspended).suspendIfPending("u1", FlowState.VISIT_ACTIVE, RouteDecision.VISIT);
        order.verify(flowStateService).clearFlow("u1");
    }

    @Test
    void routeChangeThenRefusalSuspendsTheLeftCollectionOnce() {
        useSpecialists(field, refusing(RouteDecision.FARM, FlowState.FARM_ACTIVE), visit, simpleAgro);
        when(classifier.classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.FARM))
                .thenReturn(Mono.just(RouteDecision.SIMPLE_AGRO));

        send(RouteDecision.FARM, FlowState.FIELD_ACTIVE);

        verify(suspended, times(1)).suspendIfPending(any(), any(), any());
        verify(suspended).suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD);
    }

    @Test
    void refusalWithoutACurrentCollectionNeverSuspends() {
        useSpecialists(field, farm, refusing(RouteDecision.VISIT, FlowState.VISIT_ACTIVE), simpleAgro);
        when(classifier.classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.VISIT))
                .thenReturn(Mono.just(RouteDecision.SIMPLE_AGRO));

        send(RouteDecision.VISIT, FlowState.NONE);

        verify(suspended, never()).suspendIfPending(any(), any(), any());
    }

    @Test
    void resumedSpecialistRefusingAnswersNobodyAndTheTaskStaysTaken() {
        useSpecialists(refusing(RouteDecision.FIELD, FlowState.FIELD_ACTIVE), simpleAgro);
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask), Optional.empty());
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.NONE);

        assertThat(service.resume("u1").collectList().block()).containsExactly(AiService.NOBODY_ANSWERS, DONE);
        assertThat(service.resume("u1").collectList().block()).containsExactly(EXPIRED, DONE);
        verifyNoInteractions(classifier);
    }

    @Test
    void attachmentDoesNotSuspend() {
        when(attachmentReader.read("QUJD", "application/pdf")).thenReturn(Flux.just("tabela"));

        List<String> out = service.sendMessage("msg", "QUJD", "application/pdf", "u1").collectList().block();

        assertThat(out).containsExactly("tabela", DONE);
        verify(suspended, never()).suspendIfPending(any(), any(), any());
    }

    @Test
    void attachmentKeepsTheCardAndTheNoticeComesBeforeDone() {
        when(attachmentReader.read("QUJD", "application/pdf")).thenReturn(Flux.just("tabela"));
        when(suspended.notice("u1")).thenReturn(Flux.just(CARD));

        List<String> out = service.sendMessage("msg", "QUJD", "application/pdf", "u1").collectList().block();

        assertThat(out).containsExactly("tabela", CARD, DONE);
        verify(suspended, never()).suspendIfPending(any(), any(), any());
        verify(suspended, never()).take(any());
    }

    @Test
    void failingAttachmentStillCarriesTheNoticeBeforeDone() {
        when(attachmentReader.read("QUJD", "application/pdf")).thenReturn(Flux.error(new IllegalStateException("x")));
        when(suspended.notice("u1")).thenReturn(Flux.just(CARD));

        List<String> out = service.sendMessage("msg", "QUJD", "application/pdf", "u1").collectList().block();

        assertThat(out).hasSize(3);
        assertThat(out.get(1)).isEqualTo(CARD);
        assertThat(out.get(2)).isEqualTo(DONE);
    }

    @Test
    void noticeComesBeforeDone() {
        when(suspended.notice("u1")).thenReturn(Flux.just(CARD));

        assertThat(send(RouteDecision.FARM, FlowState.FIELD_ACTIVE)).containsExactly(THINKING, "farm", CARD, DONE);
    }

    @Test
    void resumeWithoutTaskSaysExpired() {
        when(suspended.take("u1")).thenReturn(Optional.empty());

        assertThat(service.resume("u1").collectList().block()).containsExactly(EXPIRED, DONE);
        verifyNoInteractions(classifier);
    }

    @Test
    void resumeRestoresFlowAndCallsSpecialistWithResumeMessage() {
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask));
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.NONE);

        assertThat(service.resume("u1").collectList().block()).containsExactly("field", DONE);

        verify(flowStateService).setFlow("u1", FlowState.FIELD_ACTIVE);
        assertThat(field.messages).containsExactly(SuspendedTaskService.resumeMessage(fieldTask));
        verify(suspended, never()).suspendIfPending(any(), any(), any());
    }

    @Test
    void resumeSwapsCurrentCollection() {
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask));
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.VISIT_ACTIVE);
        when(suspended.notice("u1")).thenReturn(Flux.just(CARD));

        assertThat(service.resume("u1").collectList().block()).containsExactly("field", CARD, DONE);

        assertThat(log).containsExactly("suspend:VISIT_ACTIVE", "answer:FIELD");
        verify(suspended).suspendIfPending("u1", FlowState.VISIT_ACTIVE, RouteDecision.VISIT);
    }

    @Test
    void doubleResumeSecondExpired() {
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask), Optional.empty());
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.NONE);

        assertThat(service.resume("u1").collectList().block()).containsExactly("field", DONE);
        assertThat(service.resume("u1").collectList().block()).containsExactly(EXPIRED, DONE);
        assertThat(field.messages).hasSize(1);
    }

    @Test
    void routerResumeDecisionResumes() {
        when(suspended.peek("u1")).thenReturn(Optional.of(fieldTask));
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask));
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.SIMPLE_AGRO_ACTIVE);
        when(classifier.classify("volta para o talhão", FlowState.SIMPLE_AGRO_ACTIVE, FlowState.FIELD_ACTIVE, null))
                .thenReturn(Mono.just(RouteDecision.RESUME));

        List<String> out = service.sendMessage("volta para o talhão", null, null, "u1").collectList().block();

        assertThat(out).containsExactly(THINKING, "field", DONE);
        assertThat(field.messages).containsExactly(SuspendedTaskService.resumeMessage(fieldTask, "volta para o talhão"));
        verify(flowStateService).setFlow("u1", FlowState.FIELD_ACTIVE);
    }

    @Test
    void textResumeCarriesWhatThePersonJustSaid() {
        when(suspended.peek("u1")).thenReturn(Optional.of(fieldTask));
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask));
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.SIMPLE_AGRO_ACTIVE);
        when(classifier.classify("12 hectares", FlowState.SIMPLE_AGRO_ACTIVE, FlowState.FIELD_ACTIVE, null))
                .thenReturn(Mono.just(RouteDecision.RESUME));

        service.sendMessage("12 hectares", null, null, "u1").collectList().block();

        assertThat(field.messages).containsExactly(SuspendedTaskService.resumeMessage(fieldTask, "12 hectares"));
        assertThat(field.messages.get(0)).endsWith("12 hectares");
    }

    @Test
    void buttonResumeHasNoCurrentMessage() {
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask));
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.NONE);

        service.resume("u1").collectList().block();

        assertThat(field.messages).containsExactly(SuspendedTaskService.resumeMessage(fieldTask, null));
        assertThat(field.messages.get(0)).doesNotContain("A pessoa acabou de dizer");
    }

    @Test
    void resumeAfterARefusalAlsoCarriesTheMessage() {
        useSpecialists(field, refusing(RouteDecision.VISIT, FlowState.VISIT_ACTIVE), simpleAgro);
        when(suspended.peek("u1")).thenReturn(Optional.of(fieldTask));
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask));
        when(classifier.classify("12 hectares", FlowState.NONE, FlowState.FIELD_ACTIVE, RouteDecision.VISIT))
                .thenReturn(Mono.just(RouteDecision.RESUME));

        send("12 hectares", RouteDecision.VISIT, FlowState.VISIT_ACTIVE, FlowState.FIELD_ACTIVE);

        assertThat(field.messages).containsExactly(SuspendedTaskService.resumeMessage(fieldTask, "12 hectares"));
    }

    @Test
    void resumeWithNoSuspendedTaskIsTreatedAsGeneralAssistant() {
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.NONE);
        when(classifier.classify("msg", FlowState.NONE, FlowState.NONE, null))
                .thenReturn(Mono.just(RouteDecision.RESUME));

        List<String> out = service.sendMessage("msg", null, null, "u1").collectList().block();

        assertThat(out).containsExactly(THINKING, "simple_agro", DONE);
        verify(suspended, never()).take(any());
        assertThat(out).doesNotContain(EXPIRED);
    }

    @Test
    void resumeAfterARefusalWithNoSuspendedTaskIsTreatedAsGeneralAssistant() {
        useSpecialists(field, refusing(RouteDecision.VISIT, FlowState.VISIT_ACTIVE), simpleAgro);
        when(classifier.classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.VISIT))
                .thenReturn(Mono.just(RouteDecision.RESUME));

        List<String> out = send(RouteDecision.VISIT, FlowState.VISIT_ACTIVE);

        assertThat(out).doesNotContain(EXPIRED);
        assertThat(simpleAgro.messages).containsExactly("msg");
        verify(suspended, never()).take(any());
    }

    @Test
    void resumingTheSameRouteAsTheCurrentCollectionSnapshotsTheCurrentOneAsTheSwap() {
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask));
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.FIELD_ACTIVE);

        service.resume("u1").collectList().block();

        InOrder order = inOrder(suspended);
        order.verify(suspended).take("u1");
        order.verify(suspended).suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD);
        assertThat(log).containsExactly("suspend:FIELD_ACTIVE", "answer:FIELD");
    }

    @Test
    void textResumeOnTheSameRouteAsTheCurrentCollectionAlsoSwaps() {
        when(suspended.peek("u1")).thenReturn(Optional.of(fieldTask));
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask));
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.FIELD_ACTIVE);
        when(classifier.classify("12 hectares", FlowState.FIELD_ACTIVE, FlowState.FIELD_ACTIVE, null))
                .thenReturn(Mono.just(RouteDecision.RESUME));

        service.sendMessage("12 hectares", null, null, "u1").collectList().block();

        verify(suspended).suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD);
        assertThat(log).containsExactly("suspend:FIELD_ACTIVE", "answer:FIELD");
    }

    @Test
    void discardForgetsTheTaskAndSaysSo() {
        assertThat(service.discard("u1").collectList().block()).containsExactly("Tarefa descartada.", DONE);

        verify(suspended).discard("u1");
    }
}
