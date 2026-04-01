package com.safralogic.backend.modules.ai.application.worker;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Component
public class RouterWorker {

    private final ChatClient routerAgent;
    private final ChatClient routerContextAgent;
    private final ChatClient farmRouterContextAgent;
    private final ChatClient fieldRouterContextAgent;
    private final ChatClient operationRouterContextAgent;
    private final ChatClient operationCreationRouterContextAgent;

    public RouterWorker(
            @Qualifier("routerAgent") ChatClient routerAgent,
            @Qualifier("routerContextAgent") ChatClient routerContextAgent,
            @Qualifier("farmRouterContextAgent") ChatClient farmRouterContextAgent,
            @Qualifier("fieldRouterContextAgent") ChatClient fieldRouterContextAgent,
            @Qualifier("operationRouterContextAgent") ChatClient operationRouterContextAgent,
            @Qualifier("operationCreationRouterContextAgent") ChatClient operationCreationRouterContextAgent) {
        this.routerAgent = routerAgent;
        this.routerContextAgent = routerContextAgent;
        this.farmRouterContextAgent = farmRouterContextAgent;
        this.fieldRouterContextAgent = fieldRouterContextAgent;
        this.operationRouterContextAgent = operationRouterContextAgent;
        this.operationCreationRouterContextAgent = operationCreationRouterContextAgent;
    }

    public Mono<RouteDecision> classifyIntent(String message) {
        return Mono.fromCallable(() -> {
            String content = routerAgent.prompt().user(message).call().content();
            if (content == null) return RouteDecision.GENERAL;
            String trimmed = content.trim().toUpperCase();
            if (trimmed.contains("PRODUCER_REGISTRATION")) return RouteDecision.PRODUCER_REGISTRATION;
            if (trimmed.contains("FARM_CREATION")) return RouteDecision.FARM_CREATION;
            if (trimmed.contains("FIELD_CREATION")) return RouteDecision.FIELD_CREATION;
            if (trimmed.contains("OPERATION_QUERY")) return RouteDecision.OPERATION_QUERY;
            if (trimmed.contains("OPERATION_CREATION")) return RouteDecision.OPERATION_CREATION;
            if (trimmed.contains("SOIL_ANALYSIS_QUERY")) return RouteDecision.SOIL_ANALYSIS_QUERY;
            return RouteDecision.GENERAL;
        })
        .subscribeOn(Schedulers.boundedElastic())
        .onErrorReturn(RouteDecision.GENERAL);
    }

    public Mono<RouteDecision> classifyWithContext(String message) {
        return Mono.fromCallable(() -> {
            String content = routerContextAgent.prompt().user(message).call().content();
            if (content == null) return RouteDecision.REGISTRATION_DATA;
            String trimmed = content.trim().toUpperCase();
            if (trimmed.contains("PRODUCER_REGISTRATION")) return RouteDecision.PRODUCER_REGISTRATION;
            if (trimmed.contains("GENERAL")) return RouteDecision.GENERAL;
            return RouteDecision.REGISTRATION_DATA;
        })
        .subscribeOn(Schedulers.boundedElastic())
        .onErrorReturn(RouteDecision.REGISTRATION_DATA);
    }

    public Mono<RouteDecision> classifyFarmContext(String message) {
        return Mono.fromCallable(() -> {
            String content = farmRouterContextAgent.prompt().user(message).call().content();
            if (content == null) return RouteDecision.FARM_DATA;
            String trimmed = content.trim().toUpperCase();
            if (trimmed.contains("FARM_CREATION")) return RouteDecision.FARM_CREATION;
            if (trimmed.contains("GENERAL")) return RouteDecision.GENERAL;
            return RouteDecision.FARM_DATA;
        })
        .subscribeOn(Schedulers.boundedElastic())
        .onErrorReturn(RouteDecision.FARM_DATA);
    }

    public Mono<RouteDecision> classifyFieldContext(String message) {
        return Mono.fromCallable(() -> {
            String content = fieldRouterContextAgent.prompt().user(message).call().content();
            if (content == null) return RouteDecision.FIELD_DATA;
            String trimmed = content.trim().toUpperCase();
            if (trimmed.contains("FIELD_CREATION")) return RouteDecision.FIELD_CREATION;
            if (trimmed.contains("GENERAL")) return RouteDecision.GENERAL;
            return RouteDecision.FIELD_DATA;
        })
        .subscribeOn(Schedulers.boundedElastic())
        .onErrorReturn(RouteDecision.FIELD_DATA);
    }

    public Mono<RouteDecision> classifyOperationContext(String message) {
        return Mono.fromCallable(() -> {
            String content = operationRouterContextAgent.prompt().user(message).call().content();
            if (content == null) return RouteDecision.OPERATION_QUERY;
            String trimmed = content.trim().toUpperCase();
            if (trimmed.contains("GENERAL")) return RouteDecision.GENERAL;
            return RouteDecision.OPERATION_QUERY;
        })
        .subscribeOn(Schedulers.boundedElastic())
        .onErrorReturn(RouteDecision.OPERATION_QUERY);
    }

    public Mono<RouteDecision> classifyOperationCreationContext(String message) {
        return Mono.fromCallable(() -> {
            String content = operationCreationRouterContextAgent.prompt().user(message).call().content();
            if (content == null) return RouteDecision.OPERATION_CREATION;
            String trimmed = content.trim().toUpperCase();
            if (trimmed.contains("GENERAL")) return RouteDecision.GENERAL;
            return RouteDecision.OPERATION_CREATION;
        })
        .subscribeOn(Schedulers.boundedElastic())
        .onErrorReturn(RouteDecision.OPERATION_CREATION);
    }
}
