package com.safralogic.backend.modules.ai.application.service;

import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.ai.application.worker.ChatWorker;
import com.safralogic.backend.modules.ai.application.worker.OcrWorker;
import com.safralogic.backend.modules.ai.application.worker.ProducerCreationWorker;
import com.safralogic.backend.modules.ai.application.worker.RouterWorker;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class AiServiceTest {

    @Mock private OcrWorker ocrWorker;
    @Mock private ProducerCreationWorker producerCreationWorker;
    @Mock private ChatWorker chatWorker;
    @Mock private RouterWorker routerWorker;

    private AiService aiService;

    @BeforeEach
    void setUp() {
        aiService = new AiService(ocrWorker, producerCreationWorker, chatWorker, routerWorker);
    }

    @Test
    @DisplayName("Deve delegar ao OcrWorker quando fileBase64 está presente")
    void should_delegate_to_ocr_worker_when_file_is_present() {
        when(ocrWorker.extractTextStream("YmFzZTY0ZGF0YQ==", "application/pdf", "Extraia"))
                .thenReturn(Flux.just("resultado ocr"));

        StepVerifier.create(aiService.sendMessage("Extraia", "YmFzZTY0ZGF0YQ==", "application/pdf", "user-123"))
                .expectNext("resultado ocr")
                .verifyComplete();

        verify(ocrWorker).extractTextStream("YmFzZTY0ZGF0YQ==", "application/pdf", "Extraia");
        verifyNoInteractions(chatWorker, producerCreationWorker, routerWorker);
    }

    @Test
    @DisplayName("Deve delegar ao ProducerCreationWorker quando mensagem é sobre produtor")
    void should_delegate_to_producer_worker_when_producer_related() {
        when(routerWorker.isProducerRegistration("Quero criar um produtor")).thenReturn(Mono.just(true));
        when(producerCreationWorker.guide("Quero criar um produtor", "user-123"))
                .thenReturn(Flux.just("Vou ajudar com o cadastro"));

        StepVerifier.create(aiService.sendMessage("Quero criar um produtor", null, null, "user-123"))
                .expectNext("Vou ajudar com o cadastro")
                .verifyComplete();

        verify(producerCreationWorker).guide("Quero criar um produtor", "user-123");
        verifyNoInteractions(chatWorker, ocrWorker);
    }

    @Test
    @DisplayName("Deve delegar ao ChatWorker quando fileBase64 é null e não relacionado a produtor")
    void should_delegate_to_chat_worker_when_file_is_null() {
        when(routerWorker.isProducerRegistration("Olá")).thenReturn(Mono.just(false));
        when(chatWorker.chat("Olá")).thenReturn(Flux.just("resposta chat"));

        StepVerifier.create(aiService.sendMessage("Olá", null, null, "user-123"))
                .expectNext("resposta chat")
                .verifyComplete();

        verifyNoInteractions(ocrWorker, producerCreationWorker);
    }

    @Test
    @DisplayName("Deve delegar ao ChatWorker quando fileBase64 é vazio")
    void should_delegate_to_chat_worker_when_file_is_empty() {
        when(routerWorker.isProducerRegistration("Olá")).thenReturn(Mono.just(false));
        when(chatWorker.chat("Olá")).thenReturn(Flux.just("resposta chat"));

        StepVerifier.create(aiService.sendMessage("Olá", "", null, "user-123"))
                .expectNext("resposta chat")
                .verifyComplete();

        verifyNoInteractions(ocrWorker, producerCreationWorker);
    }
}
