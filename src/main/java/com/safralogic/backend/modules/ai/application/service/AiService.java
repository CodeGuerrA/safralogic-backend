package com.safralogic.backend.modules.ai.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.worker.ChatWorker;
import com.safralogic.backend.modules.ai.application.worker.OcrWorker;
import com.safralogic.backend.modules.ai.application.worker.ProducerCreationWorker;
import com.safralogic.backend.modules.ai.application.worker.RouterWorker;

import reactor.core.publisher.Flux;

@Service
public class AiService {

    private final OcrWorker ocrWorker;
    private final ProducerCreationWorker producerCreationWorker;
    private final ChatWorker chatWorker;
    private final RouterWorker routerWorker;

    public AiService(OcrWorker ocrWorker,
            ProducerCreationWorker producerCreationWorker,
            ChatWorker chatWorker,
            RouterWorker routerWorker) {
        this.ocrWorker = ocrWorker;
        this.producerCreationWorker = producerCreationWorker;
        this.chatWorker = chatWorker;
        this.routerWorker = routerWorker;
    }

    public Flux<String> sendMessage(String message, String fileBase64, String mimeType, String userId) {
        if (fileBase64 != null && !fileBase64.isEmpty()) {
            return ocrWorker.extractTextStream(fileBase64, mimeType, message);
        }

        return routerWorker.isProducerRegistration(message)
                .flatMapMany(isProducerRegistration -> isProducerRegistration
                        ? producerCreationWorker.guide(message, userId)
                        : chatWorker.chat(message));
    }
}
