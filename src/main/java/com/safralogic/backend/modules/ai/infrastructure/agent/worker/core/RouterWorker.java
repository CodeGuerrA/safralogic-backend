package com.safralogic.backend.modules.ai.infrastructure.agent.worker.core;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Component
public class RouterWorker {

    private final ChatClient routerAgent;

    public RouterWorker(@Qualifier("routerAgent") ChatClient routerAgent) {
        this.routerAgent = routerAgent;
    }

    public Mono<RouteDecision> classifyIntent(String message, FlowState currentFlow) {
        return Mono.fromCallable(() -> {
            String prompt = String.format(
                    "Current Flow: %s\nUser Message: %s",
                    currentFlow != null ? currentFlow.name() : "NONE",
                    message);
            String content = routerAgent.prompt().user(prompt).call().content();
            if (content == null)
                return RouteDecision.SIMPLE_AGRO;
            String trimmed = content.trim().toUpperCase();
            return switch (trimmed) {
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
        })
                .subscribeOn(Schedulers.boundedElastic())
                .onErrorReturn(RouteDecision.SIMPLE_AGRO);
    }
}
