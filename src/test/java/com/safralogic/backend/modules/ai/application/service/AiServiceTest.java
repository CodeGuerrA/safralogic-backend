package com.safralogic.backend.modules.ai.application.service;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;

import com.safralogic.backend.modules.ai.application.worker.OcrWorker;

import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class AiServiceTest {

    @Mock
    private OcrWorker ocrWorker;

    @Mock
    private ChatClient chatAgent;

    @Mock
    private ChatClient.ChatClientRequestSpec requestSpec;

    @Mock
    private ChatClient.StreamResponseSpec streamSpec;

    private AiService aiService;

    @BeforeEach
    void setUp() {
        aiService = new AiService(ocrWorker, chatAgent);
    }

    @Test
    @DisplayName("Deve delegar ao OcrWorker quando fileBase64 está presente")
    void should_delegate_to_ocr_worker_when_file_is_present() {
        String fileBase64 = "base64data";
        String mimeType = "application/pdf";
        String message = "Extraia os dados";
        String userId = "user-123";

        when(ocrWorker.extractTextStream(fileBase64, mimeType, message))
                .thenReturn(Flux.just("resultado ocr"));

        Flux<String> result = aiService.sendMessage(message, fileBase64, mimeType, userId);

        StepVerifier.create(result)
                .expectNext("resultado ocr")
                .verifyComplete();

        verify(ocrWorker).extractTextStream(fileBase64, mimeType, message);
        verifyNoInteractions(chatAgent);
    }

    @Test
    @DisplayName("Deve delegar ao chatAgent quando fileBase64 é null")
    void should_delegate_to_chat_agent_when_file_is_null() {
        String message = "Olá";
        String userId = "user-123";

        when(chatAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user(message)).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("resposta chat"));

        Flux<String> result = aiService.sendMessage(message, null, null, userId);

        StepVerifier.create(result)
                .expectNext("resposta chat")
                .verifyComplete();

        verify(chatAgent).prompt();
        verify(requestSpec).system(contains(userId));
        verifyNoInteractions(ocrWorker);
    }

    @Test
    @DisplayName("Deve delegar ao chatAgent quando fileBase64 é vazio")
    void should_delegate_to_chat_agent_when_file_is_empty() {
        String message = "Olá";
        String userId = "user-123";

        when(chatAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user(message)).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("resposta chat"));

        Flux<String> result = aiService.sendMessage(message, "", null, userId);

        StepVerifier.create(result)
                .expectNext("resposta chat")
                .verifyComplete();

        verifyNoInteractions(ocrWorker);
    }
}
