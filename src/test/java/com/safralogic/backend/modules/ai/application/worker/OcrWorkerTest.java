package com.safralogic.backend.modules.ai.application.worker;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Base64;
import java.util.function.Consumer;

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
@SuppressWarnings("unchecked")
class OcrWorkerTest {

    @Mock
    private ChatClient ocrAgent;

    @Mock
    private SoilAnalysisWorker soilAnalysisWorker;

    @Mock
    private ChatClient.ChatClientRequestSpec requestSpec;

    @Mock
    private ChatClient.StreamResponseSpec streamSpec;

    private OcrWorker ocrWorker;

    private static final String VALID_BASE64 = Base64.getEncoder()
            .encodeToString("fake-pdf-content".getBytes());
    private static final String VALID_MIME = "application/pdf";
    private static final String RAW_JSON = "{\"lab\":\"Lab\",\"data_laudo\":null,\"num_amostras\":1,\"amostras\":[]}";

    @BeforeEach
    void setUp() {
        ocrWorker = new OcrWorker(ocrAgent, soilAnalysisWorker);
    }

    @Test
    @DisplayName("Deve executar pipeline Step1→Step2 quando input é válido")
    void should_execute_full_pipeline_when_input_is_valid() {
        when(ocrAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(any(String.class))).thenReturn(requestSpec);
        when(requestSpec.user(any(Consumer.class))).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just(RAW_JSON));

        when(soilAnalysisWorker.normalizeStream(RAW_JSON))
                .thenReturn(Flux.just("## Lab | — | 1 amostras"));

        StepVerifier.create(ocrWorker.extractTextStream(VALID_BASE64, VALID_MIME, "qualquer mensagem"))
                .expectNext("## Lab | — | 1 amostras")
                .verifyComplete();

        verify(ocrAgent).prompt();
        verify(soilAnalysisWorker).normalizeStream(RAW_JSON);
    }

    @Test
    @DisplayName("Deve retornar erro quando fileBase64 é null")
    void should_return_error_when_file_is_null() {
        StepVerifier.create(ocrWorker.extractTextStream(null, VALID_MIME, "msg"))
                .expectError(AiIntegrationException.class)
                .verify();

        verifyNoInteractions(ocrAgent, soilAnalysisWorker);
    }

    @Test
    @DisplayName("Deve retornar erro quando fileBase64 é vazio")
    void should_return_error_when_file_is_empty() {
        StepVerifier.create(ocrWorker.extractTextStream("", VALID_MIME, "msg"))
                .expectError(AiIntegrationException.class)
                .verify();

        verifyNoInteractions(ocrAgent, soilAnalysisWorker);
    }

    @Test
    @DisplayName("Deve retornar erro quando MIME não é suportado")
    void should_return_error_when_mime_is_not_supported() {
        StepVerifier.create(ocrWorker.extractTextStream(VALID_BASE64, "text/plain", "msg"))
                .expectError(AiIntegrationException.class)
                .verify();

        verifyNoInteractions(ocrAgent, soilAnalysisWorker);
    }

    @Test
    @DisplayName("Deve retornar erro quando base64 é inválido")
    void should_return_error_when_base64_is_invalid() {
        StepVerifier.create(ocrWorker.extractTextStream("!!!not-base64!!!", VALID_MIME, "msg"))
                .expectError(AiIntegrationException.class)
                .verify();

        verifyNoInteractions(ocrAgent, soilAnalysisWorker);
    }
}
