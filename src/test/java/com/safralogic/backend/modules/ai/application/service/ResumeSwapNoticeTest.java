package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.application.port.Specialist;
import com.safralogic.backend.modules.ai.application.port.TaskSnapshotter;
import com.safralogic.backend.modules.ai.application.task.CollectedItem;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;
import com.safralogic.backend.modules.ai.infrastructure.store.CaffeinePendingActionStore;
import com.safralogic.backend.modules.ai.infrastructure.store.CaffeineSuspendedTaskStore;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Defeito F (07/12): a pessoa apertou Retomar na verificação de clima em espera, o especialista de operações respondeu
 * e, logo abaixo da resposta, o cartão "Você estava em: verificação de risco de pulverização" voltou. A retomada guarda
 * a coleta aberta da mesma rota como troca, e o retrato dela lê a mesma memória (os especialistas de ferramentas
 * dividem a conversa): o que ele devolve é a própria tarefa retomada, que voltava ao cofre e ao cartão. Cofres, fluxo e
 * serviço são os reais; o retrato e os especialistas são falsos.
 */
class ResumeSwapNoticeTest {

    private static final String USER = "u1";

    private final SuspendedTask sprayCheck = new SuspendedTask(FlowState.OPERATION_ACTIVE, RouteDecision.OPERATION,
            "verificação de risco de pulverização no talhão 01",
            List.of(new CollectedItem("Fazenda", "Boa Vista"), new CollectedItem("Talhão", "Talhão 01")),
            List.of("Data"));

    private TaskSnapshotter snapshotter;
    private CaffeineSuspendedTaskStore store;
    private FlowStateService flowStateService;
    private SuspendResumeCycle cycle;

    private static Specialist specialist(RouteDecision route, String reply) {
        return new Specialist() {
            @Override
            public RouteDecision route() {
                return route;
            }

            @Override
            public Flux<String> answer(String message, String userId) {
                return Flux.just(reply);
            }
        };
    }

    @BeforeEach
    void setUp() {
        snapshotter = mock(TaskSnapshotter.class);
        store = new CaffeineSuspendedTaskStore();
        flowStateService = new FlowStateService();
        SuspendedTaskService suspended = new SuspendedTaskService(snapshotter, store, new CaffeinePendingActionStore(),
                task -> "card:" + task.title());
        SpecialistDispatcher dispatcher = new SpecialistDispatcher(
                List.of(specialist(RouteDecision.OPERATION, "Não é recomendado pulverizar nessa data."),
                        specialist(RouteDecision.SIMPLE_AGRO, "geral")),
                flowStateService, new RefusalHandback((conversationId, question) -> {
                }), (conversationId, text) -> {
                });
        cycle = new SuspendResumeCycle(suspended, flowStateService, dispatcher);
        store.put(USER, sprayCheck);
        flowStateService.setFlow(USER, FlowState.OPERATION_ACTIVE);
    }

    /** O que a resposta do botão Retomar mostra: a fala do especialista e, no fim, o cartão do cofre, se houver. */
    private List<String> resumeByButton() {
        return cycle.resumeTask(USER, null).concatWith(cycle.notice(USER)).collectList().block();
    }

    @Test
    void resume_theSwapSnapshotIsTheResumedTaskItself_itDoesNotGoBackToTheVaultNorToTheCard() {
        when(snapshotter.snapshot(any(), any(), any())).thenReturn(Mono.just(new SuspendedTask(
                FlowState.OPERATION_ACTIVE, RouteDecision.OPERATION, "Verificação de risco de pulverização no Talhão 01",
                List.of(new CollectedItem("Fazenda", "Boa Vista"), new CollectedItem("Talhão", "Talhão 01"),
                        new CollectedItem("Data", "09/12")),
                List.of("Hora"))));

        assertThat(resumeByButton()).containsExactly("Não é recomendado pulverizar nessa data.");
        assertThat(store.find(USER)).isEmpty();
    }

    @Test
    void resume_theOpenCollectionIsAnotherTaskOfTheSameType_itStaysAsTheSwap() {
        SuspendedTask otherField = new SuspendedTask(FlowState.OPERATION_ACTIVE, RouteDecision.OPERATION,
                "verificação de risco de pulverização no talhão 02",
                List.of(new CollectedItem("Fazenda", "Boa Vista"), new CollectedItem("Talhão", "Talhão 02")),
                List.of("Data"));
        when(snapshotter.snapshot(any(), any(), any())).thenReturn(Mono.just(otherField));

        assertThat(resumeByButton()).containsExactly("Não é recomendado pulverizar nessa data.",
                "card:verificação de risco de pulverização no talhão 02");
        assertThat(store.find(USER)).contains(otherField);
    }
}
