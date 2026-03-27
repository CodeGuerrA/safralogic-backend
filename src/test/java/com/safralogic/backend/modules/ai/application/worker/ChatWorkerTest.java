package com.safralogic.backend.modules.ai.application.worker;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;

import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("unchecked")
class ChatWorkerTest {

    @Mock private ChatClient chatAgent;
    @Mock private ChatClient.ChatClientRequestSpec requestSpec;
    @Mock private ChatClient.StreamResponseSpec streamSpec;

    private ChatWorker chatWorker;

    @BeforeEach
    void setUp() {
        chatWorker = new ChatWorker(chatAgent);
    }

    @Test
    @DisplayName("Deve retornar stream de resposta do chatAgent")
    void should_stream_response_from_chat_agent() {
        when(chatAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("Olá! ", "Como posso ajudar?"));

        StepVerifier.create(chatWorker.chat("Olá"))
                .expectNext("Olá! ")
                .expectNext("Como posso ajudar?")
                .verifyComplete();
    }

    @Test
    @DisplayName("Deve retornar mensagem de erro quando chatAgent falha")
    void should_return_error_message_on_failure() {
        when(chatAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.error(new RuntimeException("API down")));

        StepVerifier.create(chatWorker.chat("Olá"))
                .expectNextMatches(msg -> msg.contains("Erro ao processar mensagem"))
                .verifyComplete();
    }
}
