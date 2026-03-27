package com.safralogic.backend.modules.ai.application.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.worker.OcrWorker;

import reactor.core.publisher.Flux;

@Service
public class AiService {

    private final OcrWorker ocrWorker;
    private final ChatClient chatAgent;

    public AiService(OcrWorker ocrWorker, @Qualifier("chatAgent") ChatClient chatAgent) {
        this.ocrWorker = ocrWorker;
        this.chatAgent = chatAgent;
    }

    public Flux<String> sendMessage(String message, String fileBase64, String mimeType, String userId) {
        if (fileBase64 != null && !fileBase64.isEmpty()) {
            return ocrWorker.extractTextStream(fileBase64, mimeType, message);
        }

        return chatAgent.prompt()
                .user(message)
                .stream()
                .content()
                .onErrorResume(e -> Flux.just("Erro ao processar mensagem: " + e.getMessage()));
    }
}
