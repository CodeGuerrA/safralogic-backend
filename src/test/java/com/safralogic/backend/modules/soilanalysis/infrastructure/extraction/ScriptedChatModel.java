package com.safralogic.backend.modules.soilanalysis.infrastructure.extraction;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

/**
 * Modelo falso com respostas roteirizadas, uma por chamada (a última se repete).
 * Deixa o teste usar o ChatClient de verdade — a API fluente, os advisors e o
 * conversor do Spring AI — sem mock, e guarda cada prompt recebido.
 */
final class ScriptedChatModel implements ChatModel {

    private final List<String> replies;
    private final List<Prompt> prompts = new ArrayList<>();

    ScriptedChatModel(String... replies) {
        this.replies = List.of(replies);
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        String reply = replies.get(Math.min(prompts.size(), replies.size() - 1));
        prompts.add(prompt);
        return new ChatResponse(List.of(new Generation(new AssistantMessage(reply))));
    }

    List<Prompt> prompts() {
        return prompts;
    }
}
