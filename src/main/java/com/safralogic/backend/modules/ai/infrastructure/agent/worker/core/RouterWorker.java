package com.safralogic.backend.modules.ai.infrastructure.agent.worker.core;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.port.IntentClassifier;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Component
public class RouterWorker implements IntentClassifier {

    private final ChatClient routerAgent;

    public RouterWorker(@Qualifier("routerAgent") ChatClient routerAgent) {
        this.routerAgent = routerAgent;
    }

    /**
     * Classifica a mensagem. {@code suspendedFlow} e {@code excluded} vão no prompt, como aviso ao modelo; a regra
     * de que a rota que recusou não volta é da aplicação. RESUME sem tarefa em espera é engano do modelo e é
     * corrigido aqui, para a porta cumprir o que promete: só devolve RESUME quando há o que retomar.
     */
    @Override
    public Mono<RouteDecision> classify(String message, FlowState currentFlow, FlowState suspendedFlow,
            RouteDecision excluded) {
        return Mono.fromCallable(() -> {
            String prompt = String.format(
                    "Current Flow: %s\n%s%sUser Message: %s",
                    currentFlow != null ? currentFlow.name() : "NONE",
                    suspendedFlow != null && suspendedFlow != FlowState.NONE
                            ? "Suspended Task: " + suspendedFlow.name() + "\n"
                            : "",
                    excluded != null ? "Excluded Category: " + excluded.name() + "\n" : "",
                    message);
            return withoutOrphanResume(parse(routerAgent.prompt().user(prompt).call().content()), suspendedFlow);
        })
                .subscribeOn(Schedulers.boundedElastic())
                .onErrorReturn(RouteDecision.SIMPLE_AGRO);
    }

    /** RESUME sem tarefa em espera vai para o assistente geral, sem "expirou". */
    private static RouteDecision withoutOrphanResume(RouteDecision decision, FlowState suspendedFlow) {
        boolean hasSuspendedTask = suspendedFlow != null && suspendedFlow != FlowState.NONE;
        return decision == RouteDecision.RESUME && !hasSuspendedTask ? RouteDecision.SIMPLE_AGRO : decision;
    }

    private static RouteDecision parse(String content) {
        if (content == null)
            return RouteDecision.SIMPLE_AGRO;
        String trimmed = content.trim().toUpperCase();
        return switch (trimmed) {
            case String s when s.contains("RESUME") -> RouteDecision.RESUME;
            case String s when s.contains("PRODUCER") -> RouteDecision.PRODUCER;
            case String s when s.contains("FARM") -> RouteDecision.FARM;
            case String s when s.contains("FIELD") -> RouteDecision.FIELD;
            case String s when s.contains("OPERATION") -> RouteDecision.OPERATION;
            case String s when s.contains("SOIL_ANALYSIS") -> RouteDecision.SOIL_ANALYSIS;
            case String s when s.contains("SEASON_RESULT") -> RouteDecision.SEASON_RESULT;
            case String s when s.contains("VISIT") -> RouteDecision.VISIT;
            case String s when s.contains("SIMPLE_AGRO") -> RouteDecision.SIMPLE_AGRO;
            default -> RouteDecision.SIMPLE_AGRO;
        };
    }
}
