package com.safralogic.backend.modules.ai.application.service;

import java.util.Optional;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.port.Specialist;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * O ciclo da tarefa em espera no chat: pôr a coleta aberta em espera quando a pessoa muda de assunto, devolvê-la
 * ao especialista dela na retomada e dar o cartão e o descarte. O roteamento da mensagem fica no
 * {@link AiService}, que só chama este ciclo.
 */
@Service
@RequiredArgsConstructor
public class SuspendResumeCycle {

    /**
     * A tarefa em espera some com a conversa parada ({@link ChatRetention#IDLE}); o botão ou o pedido chegou tarde.
     */
    static final String EXPIRED = "Essa tarefa expirou. Me diga de novo o que quer fazer.";

    private final SuspendedTaskService suspendedTasks;
    private final FlowStateService flowStateService;
    private final SpecialistDispatcher specialists;

    /** O fluxo da tarefa em espera, ou {@link FlowState#NONE} se não há. */
    FlowState suspendedFlow(String userId) {
        return suspendedTasks.peek(userId).map(SuspendedTask::flow).orElse(FlowState.NONE);
    }

    /** Se a troca de assunto deixou uma tarefa em espera, o cartão dela fecha a resposta de texto. */
    Flux<String> notice(String userId) {
        return suspendedTasks.notice(userId);
    }

    /** O botão "Descartar": esquece a tarefa em espera. */
    void discard(String userId) {
        suspendedTasks.discard(userId);
    }

    /** A pessoa foi para outro assunto: a coleta aberta fica em espera antes de o novo especialista responder. */
    Mono<Void> suspendOnRouteChange(String userId, FlowState currentFlow, RouteDecision decision) {
        Optional<Specialist> leaving = specialists.owningFlow(currentFlow);
        if (leaving.isEmpty() || leaving.get().route() == decision) {
            return Mono.empty();
        }
        return suspendedTasks.suspendIfPending(userId, currentFlow, leaving.get().route());
    }

    /**
     * Devolve a tarefa em espera ao especialista dela: o retrato vai para a memória da conversa, como nota do
     * assistente, e a fala da pessoa (ou o pedido fixo de retomar, no botão) como mensagem. Primeiro tira a tarefa
     * do cofre, depois guarda a coleta que a pessoa tinha aberta (a troca, mesmo que seja da mesma rota: a coleta
     * atual não pode se perder nem ser misturada com a retomada) e só então o especialista responde. Sem tarefa
     * (expirou, ou já foi retomada), avisa. {@code currentMessage} é o que a pessoa acabou de dizer na retomada
     * por texto (vai junto, para o dado não se perder); o botão não tem mensagem. Se o especialista recusar, a
     * recusa sai da memória e a nota fica: o fluxo dele continua marcado, então a próxima mensagem retoma pela nota.
     */
    Flux<String> resumeTask(String userId, String currentMessage) {
        return Flux.defer(() -> {
            Optional<SuspendedTask> taken = suspendedTasks.take(userId);
            if (taken.isEmpty()) {
                return Flux.just(EXPIRED);
            }
            SuspendedTask task = taken.get();
            return suspendCurrentCollection(userId, flowStateService.getFlow(userId))
                    .thenMany(Flux.defer(() -> specialists.answer(task.route(),
                            ResumeContext.userMessage(currentMessage), userId, ResumeContext.memoryNote(task),
                            () -> Flux.just(SpecialistDispatcher.NOBODY_ANSWERS))));
        });
    }

    /**
     * Guarda a coleta aberta, seja qual for a rota dela; fluxo sem especialista dono (como NONE) não tem o que
     * guardar.
     */
    private Mono<Void> suspendCurrentCollection(String userId, FlowState currentFlow) {
        return specialists.owningFlow(currentFlow)
                .map(leaving -> suspendedTasks.suspendIfPending(userId, currentFlow, leaving.route()))
                .orElseGet(Mono::empty);
    }

    /**
     * Só a coleta que estava aberta quando a mensagem chegou fica em espera: o especialista que acabou de entrar
     * e recusou não tem coleta própria, e a troca de rota já guardou a anterior (em {@link #suspendOnRouteChange}).
     */
    Mono<Void> suspendIfStillInTheRefusedCollection(String userId, FlowState startFlow, RouteDecision refused) {
        Optional<Specialist> leaving = specialists.owningFlow(startFlow);
        if (leaving.isEmpty() || leaving.get().route() != refused) {
            return Mono.empty();
        }
        return suspendedTasks.suspendIfPending(userId, startFlow, leaving.get().route());
    }
}
