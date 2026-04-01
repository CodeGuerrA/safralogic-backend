package com.safralogic.backend.modules.ai.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.worker.ChatWorker;
import com.safralogic.backend.modules.ai.application.worker.OcrWorker;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@Service
@RequiredArgsConstructor
public class AiService {

    private final OcrWorker ocrWorker;
    private final ChatWorker chatWorker;

    public Flux<String> sendMessage(String message, String fileBase64, String mimeType, String userId) {
        if (fileBase64 != null && !fileBase64.isEmpty()) {
            return ocrWorker.extractTextStream(fileBase64, mimeType, message)
                    .concatWith(Flux.just("{\"event\":\"done\"}"));
        }
        return chatWorker.chat(message, userId)
                .concatWith(Flux.just("{\"event\":\"done\"}"));
    }
}
