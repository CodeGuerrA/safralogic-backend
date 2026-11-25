package com.safralogic.backend.modules.ai.infrastructure.agent.worker.core;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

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

    /** Do nome ao destino, na ordem do enum; RESUME fica de fora porque tem a conferência própria. */
    private static final Map<String, RouteDecision> ROUTES_BY_NAME = Arrays.stream(RouteDecision.values())
            .filter(route -> route != RouteDecision.RESUME)
            .collect(Collectors.toMap(Enum::name, Function.identity(), (first, second) -> first, LinkedHashMap::new));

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

    /**
     * O modelo responde com o nome da rota, às vezes com ruído ("Route: operation", "FIELD_ACTIVE"). RESUME é
     * conferido antes, porque pesa mais que qualquer área; depois vale a primeira rota, na ordem do enum, cujo
     * nome aparece na resposta. Rota nova entra no enum e já é reconhecida aqui.
     */
    private static RouteDecision parse(String content) {
        if (content == null) {
            return RouteDecision.SIMPLE_AGRO;
        }
        String answer = content.trim().toUpperCase();
        if (answer.contains(RouteDecision.RESUME.name())) {
            return RouteDecision.RESUME;
        }
        return ROUTES_BY_NAME.entrySet().stream()
                .filter(route -> answer.contains(route.getKey()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(RouteDecision.SIMPLE_AGRO);
    }
}
