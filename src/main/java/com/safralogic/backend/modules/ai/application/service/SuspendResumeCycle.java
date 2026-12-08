package com.safralogic.backend.modules.ai.application.service;

import java.util.Optional;
import java.util.function.Function;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.port.Specialist;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * O ciclo da tarefa em espera no chat: pôr a coleta aberta em espera quando a pessoa muda de assunto, devolvê-la
 * ao especialista dela na retomada e dar o cartão e o descarte. O roteamento da mensagem fica no
 * {@link AiService}, que só chama este ciclo.
 */
@Slf4j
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

    /**
     * O botão "Descartar": esquece a tarefa em espera e deixa na memória do especialista dela a nota do descarte.
     * Sem a nota, a coleta continuava inteira na memória (que os especialistas de ferramentas dividem) e o modelo, ou
     * o retrato de uma troca de assunto seguinte, a retomava. Só a tarefa em espera sai: o fluxo e o cartão de
     * Confirmar da tarefa atual ficam como estão.
     */
    void discard(String userId) {
        suspendedTasks.discard(userId).ifPresent(task -> rememberDiscard(userId, task));
    }

    /** A memória fora do ar nunca desfaz o descarte: a tarefa já saiu do cofre. */
    private void rememberDiscard(String userId, SuspendedTask task) {
        log.info("AI suspended task discarded: route={}", task.route());
        try {
            specialists.leaveNote(task.route(), userId, CardDecisionNote.suspendedTaskDiscarded(task));
        } catch (RuntimeException e) {
            log.warn("AI suspended task discard note not stored: {}", e.getClass().getSimpleName());
        }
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
     * Responde pela rota escolhida. Se a tarefa em espera é desta mesma rota e a coleta aberta não é dela (a pessoa
     * veio de outro fluxo), o pedido é uma tarefa nova do mesmo tipo: uma nota na memória separa as duas antes da
     * fala, e a tarefa em espera fica até expirar, ser retomada ou ser trocada. Já dentro do fluxo da rota, a nota não se repete.
     * Roda depois de {@link #suspendOnRouteChange}, que pode ter posto a coleta anterior em espera.
     */
    Flux<String> answerRouted(String userId, FlowState currentFlow, RouteDecision decision, String message,
            Function<String, Flux<String>> onRefusal) {
        return Flux.defer(() -> specialists.answer(decision, message, userId,
                newTaskNote(userId, currentFlow, decision), onRefusal));
    }

    private String newTaskNote(String userId, FlowState currentFlow, RouteDecision decision) {
        boolean alreadyInTheRoute = specialists.owningFlow(currentFlow).map(s -> s.route() == decision).orElse(false);
        if (alreadyInTheRoute) {
            return null;
        }
        return suspendedTasks.peek(userId).filter(task -> task.route() == decision)
                .map(ResumeContext::newTaskNote).orElse(null);
    }

    /**
     * Devolve a tarefa em espera ao especialista dela: o retrato vai para a memória da conversa, como nota do
     * assistente, e a fala da pessoa (ou o pedido fixo de retomar, no botão) como mensagem. Primeiro tira a tarefa
     * do cofre, depois guarda a coleta que a pessoa tinha aberta (a troca, mesmo que seja da mesma rota: a coleta
     * atual não pode se perder nem ser misturada com a retomada) e só então o especialista responde. Sem tarefa
     * (expirou, ou já foi retomada), avisa. {@code currentMessage} é o que a pessoa acabou de dizer na retomada
     * por texto (vai junto, para o dado não se perder); o botão não tem mensagem. Se o especialista recusar, a
     * recusa sai da memória e a nota fica: o fluxo dele continua marcado, então a próxima mensagem retoma pela nota.
     * Se o retrato da troca sai igual à tarefa retomada (a mesma memória, lida de novo), ele não fica no cofre: a
     * tarefa que acabou de voltar não pode reaparecer como cartão na própria resposta da retomada.
     */
    Flux<String> resumeTask(String userId, String currentMessage) {
        return Flux.defer(() -> {
            Optional<SuspendedTask> taken = suspendedTasks.take(userId);
            if (taken.isEmpty()) {
                return Flux.just(EXPIRED);
            }
            SuspendedTask task = taken.get();
            return suspendCurrentCollection(userId, flowStateService.getFlow(userId))
                    .then(Mono.fromRunnable(() -> suspendedTasks.forgetIfSameAs(userId, task)))
                    .thenMany(Flux.defer(() -> specialists.answer(task.route(),
                            ResumeContext.userMessage(currentMessage), userId, ResumeContext.memoryNote(task),
                            shown -> Flux.just(SpecialistDispatcher.NOBODY_ANSWERS))));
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
