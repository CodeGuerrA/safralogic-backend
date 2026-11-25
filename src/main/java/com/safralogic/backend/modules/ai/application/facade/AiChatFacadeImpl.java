package com.safralogic.backend.modules.ai.application.facade;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.service.AiService;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@Component
@RequiredArgsConstructor
public class AiChatFacadeImpl implements AiChatFacade {

    private final AiService aiService;

    @Override
    public Flux<String> sendMessage(String message, String fileBase64, String mimeType, String userId) {
        return aiService.sendMessage(message, fileBase64, mimeType, userId);
    }

    @Override
    public Flux<String> resume(String userId) {
        return aiService.resume(userId);
    }

    @Override
    public Flux<String> discard(String userId) {
        return aiService.discard(userId);
    }
}
