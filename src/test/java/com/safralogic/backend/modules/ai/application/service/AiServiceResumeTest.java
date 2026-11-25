package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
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
        private final List<String> contexts = new ArrayList<>();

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
        public Flux<String> answer(String message, String userId, String systemContext) {
            contexts.add(systemContext);
            return answer(message, userId);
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
        useSpecialists(field, farm, visit, simpleAgro);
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
    void sendMessage_routeChangeFromACollection_suspendsItBeforeTheNewSpecialistAnswers() {
        send(RouteDecision.FARM, FlowState.FIELD_ACTIVE);

        verify(suspended).suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD);
        assertThat(log).containsExactly("suspend:FIELD_ACTIVE", "answer:FARM");
    }

    @Test
    void sendMessage_sameRoute_suspendsNothing() {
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
        service = AiServiceFixtures.aiService(attachmentReader, flowStateService, classifier,
                new RefusalHandback((conversationId, marker) -> {
                }), suspended, List.of(specialists));
    }

    @Test
    void sendMessage_refusalInsideACollection_suspendsItBeforeClearingTheFlow() {
        useSpecialists(field, farm, refusing(RouteDecision.VISIT, FlowState.VISIT_ACTIVE), simpleAgro);
        when(classifier.classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.VISIT))
                .thenReturn(Mono.just(RouteDecision.FARM));

        send(RouteDecision.VISIT, FlowState.VISIT_ACTIVE);

        InOrder order = inOrder(suspended, flowStateService);
        order.verify(suspended).suspendIfPending("u1", FlowState.VISIT_ACTIVE, RouteDecision.VISIT);
        order.verify(flowStateService).clearFlow("u1");
    }

    @Test
    void sendMessage_routeChangeThenRefusal_suspendsTheLeftCollectionOnce() {
        useSpecialists(field, refusing(RouteDecision.FARM, FlowState.FARM_ACTIVE), visit, simpleAgro);
        when(classifier.classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.FARM))
                .thenReturn(Mono.just(RouteDecision.SIMPLE_AGRO));

        send(RouteDecision.FARM, FlowState.FIELD_ACTIVE);

        verify(suspended, times(1)).suspendIfPending(any(), any(), any());
        verify(suspended).suspendIfPending("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD);
    }

    @Test
    void sendMessage_refusalWithoutACollection_suspendsNothing() {
        useSpecialists(field, farm, refusing(RouteDecision.VISIT, FlowState.VISIT_ACTIVE), simpleAgro);
        when(classifier.classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.VISIT))
                .thenReturn(Mono.just(RouteDecision.SIMPLE_AGRO));

        send(RouteDecision.VISIT, FlowState.NONE);

        verify(suspended, never()).suspendIfPending(any(), any(), any());
    }

    @Test
    void sendMessage_attachment_suspendsNothing() {
        when(attachmentReader.read("QUJD", "application/pdf")).thenReturn(Flux.just("tabela"));

        List<String> out = service.sendMessage("msg", "QUJD", "application/pdf", "u1").collectList().block();

        assertThat(out).containsExactly("tabela", DONE);
        verify(suspended, never()).suspendIfPending(any(), any(), any());
    }

    @Test
    void sendMessage_attachment_putsTheNoticeBeforeDone() {
        when(attachmentReader.read("QUJD", "application/pdf")).thenReturn(Flux.just("tabela"));
        when(suspended.notice("u1")).thenReturn(Flux.just(CARD));

        List<String> out = service.sendMessage("msg", "QUJD", "application/pdf", "u1").collectList().block();

        assertThat(out).containsExactly("tabela", CARD, DONE);
        verify(suspended, never()).suspendIfPending(any(), any(), any());
        verify(suspended, never()).take(any());
    }

    @Test
    void sendMessage_failingAttachment_stillPutsTheNoticeBeforeDone() {
        when(attachmentReader.read("QUJD", "application/pdf")).thenReturn(Flux.error(new IllegalStateException("x")));
        when(suspended.notice("u1")).thenReturn(Flux.just(CARD));

        List<String> out = service.sendMessage("msg", "QUJD", "application/pdf", "u1").collectList().block();

        assertThat(out).hasSize(3);
        assertThat(out.get(1)).isEqualTo(CARD);
        assertThat(out.get(2)).isEqualTo(DONE);
    }

    @Test
    void sendMessage_suspendedTask_putsTheNoticeBeforeDone() {
        when(suspended.notice("u1")).thenReturn(Flux.just(CARD));

        assertThat(send(RouteDecision.FARM, FlowState.FIELD_ACTIVE)).containsExactly(THINKING, "farm", CARD, DONE);
    }

    @Test
    void sendMessage_routerDecidesResume_resumesTheSuspendedTask() {
        when(suspended.peek("u1")).thenReturn(Optional.of(fieldTask));
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask));
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.SIMPLE_AGRO_ACTIVE);
        when(classifier.classify("volta para o talhão", FlowState.SIMPLE_AGRO_ACTIVE, FlowState.FIELD_ACTIVE, null))
                .thenReturn(Mono.just(RouteDecision.RESUME));

        List<String> out = service.sendMessage("volta para o talhão", null, null, "u1").collectList().block();

        assertThat(out).containsExactly(THINKING, "field", DONE);
        assertThat(field.messages).containsExactly("volta para o talhão");
        assertThat(field.contexts).containsExactly(ResumeContext.systemContext(fieldTask));
        verify(flowStateService).setFlow("u1", FlowState.FIELD_ACTIVE);
    }

    @Test
    void sendMessage_textResume_keepsWhatThePersonSaidInTheUserTurn() {
        when(suspended.peek("u1")).thenReturn(Optional.of(fieldTask));
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask));
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.SIMPLE_AGRO_ACTIVE);
        when(classifier.classify("12 hectares", FlowState.SIMPLE_AGRO_ACTIVE, FlowState.FIELD_ACTIVE, null))
                .thenReturn(Mono.just(RouteDecision.RESUME));

        service.sendMessage("12 hectares", null, null, "u1").collectList().block();

        assertThat(field.messages).containsExactly("12 hectares");
        assertThat(field.contexts).containsExactly(ResumeContext.systemContext(fieldTask));
    }

    @Test
    void sendMessage_resumeAfterARefusal_keepsTheMessageInTheUserTurn() {
        useSpecialists(field, refusing(RouteDecision.VISIT, FlowState.VISIT_ACTIVE), simpleAgro);
        when(suspended.peek("u1")).thenReturn(Optional.of(fieldTask));
        when(suspended.take("u1")).thenReturn(Optional.of(fieldTask));
        when(classifier.classify("12 hectares", FlowState.NONE, FlowState.FIELD_ACTIVE, RouteDecision.VISIT))
                .thenReturn(Mono.just(RouteDecision.RESUME));

        send("12 hectares", RouteDecision.VISIT, FlowState.VISIT_ACTIVE, FlowState.FIELD_ACTIVE);

        assertThat(field.messages).containsExactly("12 hectares");
        assertThat(field.contexts).containsExactly(ResumeContext.systemContext(fieldTask));
    }

    @Test
    void sendMessage_textResumeOnTheOpenRoute_alsoSwapsTheOpenCollection() {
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
    void discard_task_forgetsItAndSaysSo() {
        assertThat(service.discard("u1").collectList().block()).containsExactly("Tarefa descartada.", DONE);

        verify(suspended).discard("u1");
    }
}
