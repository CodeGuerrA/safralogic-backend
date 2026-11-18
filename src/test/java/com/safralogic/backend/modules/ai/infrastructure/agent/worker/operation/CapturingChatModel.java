package com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import reactor.core.publisher.Flux;

/** Modelo falso que devolve pedaços fixos e guarda cada prompt recebido (nenhuma chamada paga). */
public class CapturingChatModel implements ChatModel {

    private final List<String> chunks;
    private final List<Prompt> prompts = new ArrayList<>();

    public CapturingChatModel(String... chunks) {
        this.chunks = List.of(chunks);
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        prompts.add(prompt);
        return new ChatResponse(List.of(new Generation(new AssistantMessage(String.join("", chunks)))));
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        prompts.add(prompt);
        return Flux.fromIterable(chunks)
                .map(c -> new ChatResponse(List.of(new Generation(new AssistantMessage(c)))));
    }

    public List<Prompt> prompts() {
        return prompts;
    }
}
