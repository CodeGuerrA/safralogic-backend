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

    public RouterWorker(
            @Qualifier("routerAgent") ChatClient routerAgent,
            @Qualifier("routerContextAgent") ChatClient routerContextAgent) {
        this.routerAgent = routerAgent;
        this.routerContextAgent = routerContextAgent;
    }

    public Mono<Boolean> isProducerRegistration(String message) {
        return routerAgent.prompt()
                .user(message)
                .stream()
                .content()
                .collect(Collectors.joining())
                .map(classification -> classification.trim().toUpperCase().contains("PRODUCER_REGISTRATION"))
                .onErrorReturn(false);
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
}
