package com.safralogic.backend.modules.ai.application.worker;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;

import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class SoilAnalysisWorkerTest {

    @Mock
    private ChatClient normalizationAgent;

    @Mock
    private ChatClient.ChatClientRequestSpec requestSpec;

    @Mock
    private ChatClient.StreamResponseSpec streamSpec;

    private SoilAnalysisWorker soilAnalysisWorker;

    @BeforeEach
    void setUp() {
        soilAnalysisWorker = new SoilAnalysisWorker(normalizationAgent);
    }

    @Test
    @DisplayName("Deve retornar stream de tabelas quando rawJson é válido")
    void should_return_stream_when_raw_json_is_valid() {
        String rawJson = "{\"lab\":\"Lab X\",\"data_laudo\":\"2026-03-27\",\"num_amostras\":2,\"amostras\":[]}";

        when(normalizationAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(any(String.class))).thenReturn(requestSpec);
        when(requestSpec.user(any(String.class))).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("## Lab X | 2026-03-27 | 2 amostras"));

        StepVerifier.create(soilAnalysisWorker.normalizeStream(rawJson))
                .expectNext("## Lab X | 2026-03-27 | 2 amostras")
                .verifyComplete();

        verify(normalizationAgent).prompt();
    }

    @Test
    @DisplayName("Deve retornar erro quando rawJson é vazio")
    void should_return_error_when_raw_json_is_empty() {
        StepVerifier.create(soilAnalysisWorker.normalizeStream(""))
                .expectError(AiIntegrationException.class)
                .verify();

        verifyNoInteractions(normalizationAgent);
    }

    @Test
    @DisplayName("Deve retornar erro quando rawJson é null")
    void should_return_error_when_raw_json_is_null() {
        StepVerifier.create(soilAnalysisWorker.normalizeStream(null))
                .expectError(AiIntegrationException.class)
                .verify();

        verifyNoInteractions(normalizationAgent);
    }
}
