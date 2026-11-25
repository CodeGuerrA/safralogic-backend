package com.safralogic.backend.modules.ai.application.service;

import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.port.SuspendedTaskNotice;
import com.safralogic.backend.modules.ai.application.port.SuspendedTaskStore;
import com.safralogic.backend.modules.ai.application.port.TaskSnapshotter;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;
import com.safralogic.backend.modules.ai.domain.port.PendingActionPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Guarda a coleta que ficou pela metade quando a pessoa muda de assunto e a devolve na retomada. Nada aqui
 * pode quebrar o chat: falha no retrato ou no cofre vira "nada guardado".
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SuspendedTaskService {

    private final TaskSnapshotter snapshotter;
    private final SuspendedTaskStore store;
    private final PendingActionPort pendingActions;
    private final SuspendedTaskNotice notice;

    /** Guarda o retrato da coleta que a pessoa está deixando; nunca termina em erro. */
    public Mono<Void> suspendIfPending(String userId, FlowState leaving, RouteDecision leavingRoute) {
        return Mono.defer(() -> {
            if (!SuspendedTask.isCollectionFlow(leaving) || pendingActions.hasPendingFor(userId)) {
                return Mono.<Void>empty();
            }
            return snapshotter.snapshot(userId, leaving, leavingRoute)
                    .doOnNext(task -> store.put(userId, task))
                    .then();
        }).onErrorResume(e -> {
            log.warn("AI suspended task not stored: {}", e.getClass().getSimpleName());
            return Mono.empty();
        });
    }

    /**
     * O evento da tarefa guardada (lido na hora da assinatura), ou nada. Com um cartão de Confirmar aberto ele
     * fica calado: o front encerra o cartão de retomar em qualquer resposta sem o aviso, e o cartão de Confirmar
     * é o ponto de volta. O aviso reaparece na resposta seguinte à resolução do cartão.
     */
    public Flux<String> notice(String userId) {
        return Flux.defer(() -> pendingActions.hasPendingFor(userId)
                ? Flux.<String>empty()
                : store.find(userId).map(notice::toEvent).map(Flux::just).orElseGet(Flux::empty));
    }

    /** Olha a tarefa guardada sem retirá-la. */
    public Optional<SuspendedTask> peek(String userId) {
        return store.find(userId);
    }

    public Optional<SuspendedTask> take(String userId) {
        return store.take(userId);
    }

    public void discard(String userId) {
        store.discard(userId);
    }

    /** O pedido que o modelo recebe ao retomar: o que já se sabe e o que falta. */
    public static String resumeMessage(SuspendedTask task) {
        StringBuilder text = new StringBuilder("Retomando a tarefa: ").append(task.title()).append(". ");
        if (!task.collected().isEmpty()) {
            text.append("Já informado: ")
                    .append(task.collected().stream()
                            .map(item -> item.label() + ": " + item.value())
                            .collect(Collectors.joining("; ")))
                    .append(". ");
        }
        return text.append("Falta: ").append(String.join(", ", task.missing()))
                .append(". Peça só o que falta.").toString();
    }
}
