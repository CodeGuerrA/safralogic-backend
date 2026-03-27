package com.safralogic.backend.modules.ai.application.worker;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import reactor.core.publisher.Flux;

@Component
public class ChatWorker {

    private final ChatClient chatAgent;

    public ChatWorker(@Qualifier("chatAgent") ChatClient chatAgent) {
        this.chatAgent = chatAgent;
    }

    public Flux<String> chat(String message) {
        return chatAgent.prompt()
                .user(message)
                .stream()
                .content()
                .onErrorResume(e -> Flux.just("Erro ao processar mensagem: " + e.getMessage()));
    }
}
