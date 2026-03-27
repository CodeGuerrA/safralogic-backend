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
    @Mock private ChatClient routerContextAgent;
    @Mock private ChatClient.ChatClientRequestSpec requestSpec;
    @Mock private ChatClient.StreamResponseSpec streamSpec;

    private RouterWorker routerWorker;

    @BeforeEach
    void setUp() {
        routerWorker = new RouterWorker(routerAgent, routerContextAgent);
    }

    // --- isProducerRegistration (comportamento existente) ---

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

    // --- classifyWithContext (novo) ---

    @Test
    @DisplayName("Deve retornar REGISTRATION_DATA para email durante fluxo ativo")
    void should_return_registration_data_for_email() {
        when(routerContextAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("REGISTRATION_DATA"));

        StepVerifier.create(routerWorker.classifyWithContext("guilherme@gmail.com"))
                .expectNext(RouteDecision.REGISTRATION_DATA)
                .verifyComplete();
    }

    @Test
    @DisplayName("Deve retornar REGISTRATION_DATA para telefone durante fluxo ativo")
    void should_return_registration_data_for_phone() {
        when(routerContextAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("REGISTRATION_DATA"));

        StepVerifier.create(routerWorker.classifyWithContext("11999998888"))
                .expectNext(RouteDecision.REGISTRATION_DATA)
                .verifyComplete();
    }

    @Test
    @DisplayName("Deve retornar REGISTRATION_DATA para CPF durante fluxo ativo")
    void should_return_registration_data_for_cpf() {
        when(routerContextAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("REGISTRATION_DATA"));

        StepVerifier.create(routerWorker.classifyWithContext("12345678909"))
                .expectNext(RouteDecision.REGISTRATION_DATA)
                .verifyComplete();
    }

    @Test
    @DisplayName("Deve retornar GENERAL para pergunta agrônomica durante fluxo ativo")
    void should_return_general_for_agronomic_question() {
        when(routerContextAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("GENERAL"));

        StepVerifier.create(routerWorker.classifyWithContext("o que é ferrugem asiática?"))
                .expectNext(RouteDecision.GENERAL)
                .verifyComplete();
    }

    @Test
    @DisplayName("Deve retornar REGISTRATION_DATA quando routerContextAgent falha (fallback seguro)")
    void should_return_registration_data_on_context_error() {
        when(routerContextAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.error(new RuntimeException("timeout")));

        StepVerifier.create(routerWorker.classifyWithContext("qualquer coisa"))
                .expectNext(RouteDecision.REGISTRATION_DATA)
                .verifyComplete();
    }

    @Test
    @DisplayName("Deve retornar PRODUCER_REGISTRATION quando classificado como tal durante fluxo ativo")
    void should_return_producer_registration_during_active_flow() {
        when(routerContextAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("PRODUCER_REGISTRATION"));

        StepVerifier.create(routerWorker.classifyWithContext("quero cadastrar outro produtor"))
                .expectNext(RouteDecision.PRODUCER_REGISTRATION)
                .verifyComplete();
    }
}
