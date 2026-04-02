package com.safralogic.backend.modules.ai.application.worker;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Component
public class RouterWorker {

    private final ChatClient routerAgent;

    public RouterWorker(@Qualifier("routerAgent") ChatClient routerAgent) {
        this.routerAgent = routerAgent;
    }

    public Mono<RouteDecision> classifyIntent(String message) {
        return Mono.fromCallable(() -> {
            String content = routerAgent.prompt().user(message).call().content();
            if (content == null)
                return RouteDecision.ORCHESTRATOR_QUERY;
            String trimmed = content.trim().toUpperCase();
            if (trimmed.contains("PRODUCER_REGISTRATION"))
                return RouteDecision.PRODUCER_REGISTRATION;
            if (trimmed.contains("FARM_CREATION"))
                return RouteDecision.FARM_CREATION;
            if (trimmed.contains("FIELD_CREATION"))
                return RouteDecision.FIELD_CREATION;
            if (trimmed.contains("OPERATION_QUERY"))
                return RouteDecision.OPERATION_QUERY;
            if (trimmed.contains("OPERATION_CREATION"))
                return RouteDecision.OPERATION_CREATION;
            if (trimmed.contains("SOIL_ANALYSIS_QUERY"))
                return RouteDecision.SOIL_ANALYSIS_QUERY;
            if (trimmed.contains("AGROTERMOS_QUERY"))
                return RouteDecision.AGROTERMOS_QUERY;
            if (trimmed.contains("AGROFIT_QUERY"))
                return RouteDecision.AGROFIT_QUERY;
            if (trimmed.contains("RESPONDE_AGRO_QUERY"))
                return RouteDecision.RESPONDE_AGRO_QUERY;
            if (trimmed.contains("ORCHESTRATOR_QUERY"))
                return RouteDecision.ORCHESTRATOR_QUERY;
            return RouteDecision.ORCHESTRATOR_QUERY;
        })
                .subscribeOn(Schedulers.boundedElastic())
                .onErrorReturn(RouteDecision.ORCHESTRATOR_QUERY);
    }
}
