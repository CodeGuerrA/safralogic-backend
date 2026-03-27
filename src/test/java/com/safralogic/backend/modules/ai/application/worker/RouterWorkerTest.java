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
class RouterWorkerTest {

    @Mock private ChatClient routerAgent;
    @Mock private ChatClient.ChatClientRequestSpec requestSpec;
    @Mock private ChatClient.StreamResponseSpec streamSpec;

    private RouterWorker routerWorker;

    @BeforeEach
    void setUp() {
        routerWorker = new RouterWorker(routerAgent);
    }

    @Test
    @DisplayName("Deve retornar true quando classificação é PRODUCER_REGISTRATION")
    void should_return_true_when_producer_registration() {
        when(routerAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("PRODUCER_REGISTRATION"));

        StepVerifier.create(routerWorker.isProducerRegistration("Quero criar um produtor"))
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    @DisplayName("Deve retornar false quando classificação é GENERAL")
    void should_return_false_when_general() {
        when(routerAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("GENERAL"));

        StepVerifier.create(routerWorker.isProducerRegistration("Como está o clima?"))
                .expectNext(false)
                .verifyComplete();
    }

    @Test
    @DisplayName("Deve retornar false quando routerAgent falha")
    void should_return_false_on_error() {
        when(routerAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.error(new RuntimeException("timeout")));

        StepVerifier.create(routerWorker.isProducerRegistration("qualquer coisa"))
                .expectNext(false)
                .verifyComplete();
    }
}
