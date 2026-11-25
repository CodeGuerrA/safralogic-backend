package com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;

import reactor.core.publisher.Flux;

/** Modelo falso que devolve pedaços fixos e guarda cada prompt recebido (nenhuma chamada paga). */
public class CapturingChatModel implements ChatModel {

    private final List<String> chunks;
    private final List<Prompt> prompts = new ArrayList<>();

    public CapturingChatModel(String... chunks) {
        this.chunks = List.of(chunks);
    }

    /**
     * Desde o Spring AI 2.0 o ChatClient parte das opções do modelo e só anexa as ferramentas quando elas
     * aceitam ferramenta, como as do AnthropicChatModel. Sem isto o modelo falso perderia as ferramentas.
     */
    @Override
    public ChatOptions getOptions() {
        return ToolCallingChatOptions.builder().build();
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
