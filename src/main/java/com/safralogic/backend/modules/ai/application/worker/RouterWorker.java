package com.safralogic.backend.modules.ai.application.worker;

import java.util.stream.Collectors;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import reactor.core.publisher.Mono;

@Component
public class RouterWorker {

    private final ChatClient routerAgent;

    public RouterWorker(@Qualifier("routerAgent") ChatClient routerAgent) {
        this.routerAgent = routerAgent;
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
}
