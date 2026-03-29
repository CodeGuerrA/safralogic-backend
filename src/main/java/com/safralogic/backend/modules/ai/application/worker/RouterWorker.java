package com.safralogic.backend.modules.ai.application.worker;

import java.util.stream.Collectors;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import reactor.core.publisher.Mono;

@Component
public class RouterWorker {

    private final ChatClient routerAgent;
    private final ChatClient routerContextAgent;
    private final ChatClient farmRouterContextAgent;
    private final ChatClient fieldRouterContextAgent;

    public RouterWorker(
            @Qualifier("routerAgent") ChatClient routerAgent,
            @Qualifier("routerContextAgent") ChatClient routerContextAgent,
            @Qualifier("farmRouterContextAgent") ChatClient farmRouterContextAgent,
            @Qualifier("fieldRouterContextAgent") ChatClient fieldRouterContextAgent) {
        this.routerAgent = routerAgent;
        this.routerContextAgent = routerContextAgent;
        this.farmRouterContextAgent = farmRouterContextAgent;
        this.fieldRouterContextAgent = fieldRouterContextAgent;
    }

    public Mono<RouteDecision> classifyIntent(String message) {
        return routerAgent.prompt()
                .user(message)
                .stream()
                .content()
                .collect(Collectors.joining())
                .map(classification -> {
                    String trimmed = classification.trim().toUpperCase();
                    if (trimmed.contains("PRODUCER_REGISTRATION")) return RouteDecision.PRODUCER_REGISTRATION;
                    if (trimmed.contains("FARM_CREATION")) return RouteDecision.FARM_CREATION;
                    if (trimmed.contains("FIELD_CREATION")) return RouteDecision.FIELD_CREATION;
                    if (trimmed.contains("OPERATION_QUERY")) return RouteDecision.OPERATION_QUERY;
                    if (trimmed.contains("SOIL_ANALYSIS_QUERY")) return RouteDecision.SOIL_ANALYSIS_QUERY;
                    return RouteDecision.GENERAL;
                })
                .onErrorReturn(RouteDecision.GENERAL);
    }

    public Mono<RouteDecision> classifyWithContext(String message) {
        return routerContextAgent.prompt()
                .user(message)
                .stream()
                .content()
                .collect(Collectors.joining())
                .map(classification -> {
                    String trimmed = classification.trim().toUpperCase();
                    if (trimmed.contains("PRODUCER_REGISTRATION")) return RouteDecision.PRODUCER_REGISTRATION;
                    if (trimmed.contains("GENERAL")) return RouteDecision.GENERAL;
                    return RouteDecision.REGISTRATION_DATA;
                })
                .onErrorReturn(RouteDecision.REGISTRATION_DATA);
    }

    public Mono<RouteDecision> classifyFarmContext(String message) {
        return farmRouterContextAgent.prompt()
                .user(message)
                .stream()
                .content()
                .collect(Collectors.joining())
                .map(classification -> {
                    String trimmed = classification.trim().toUpperCase();
                    if (trimmed.contains("FARM_CREATION")) return RouteDecision.FARM_CREATION;
                    if (trimmed.contains("GENERAL")) return RouteDecision.GENERAL;
                    return RouteDecision.FARM_DATA;
                })
                .onErrorReturn(RouteDecision.FARM_DATA);
    }

    public Mono<RouteDecision> classifyFieldContext(String message) {
        return fieldRouterContextAgent.prompt()
                .user(message)
                .stream()
                .content()
                .collect(Collectors.joining())
                .map(classification -> {
                    String trimmed = classification.trim().toUpperCase();
                    if (trimmed.contains("FIELD_CREATION")) return RouteDecision.FIELD_CREATION;
                    if (trimmed.contains("GENERAL")) return RouteDecision.GENERAL;
                    return RouteDecision.FIELD_DATA;
                })
                .onErrorReturn(RouteDecision.FIELD_DATA);
    }
}
