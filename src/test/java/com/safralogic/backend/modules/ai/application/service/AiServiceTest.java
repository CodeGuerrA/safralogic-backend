package com.safralogic.backend.modules.ai.application.service;

import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.ai.application.worker.ChatWorker;
import com.safralogic.backend.modules.ai.application.worker.FlowState;
import com.safralogic.backend.modules.ai.application.worker.OcrWorker;
import com.safralogic.backend.modules.ai.application.worker.ProducerCreationWorker;
import com.safralogic.backend.modules.ai.application.worker.RouteDecision;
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
    @Mock private FlowStateService flowStateService;

    private AiService aiService;

    @BeforeEach
    void setUp() {
        aiService = new AiService(ocrWorker, producerCreationWorker, chatWorker, routerWorker, flowStateService);
    }

    // --- OCR ---

    @Test
    @DisplayName("Deve delegar ao OcrWorker quando fileBase64 está presente")
    void should_delegate_to_ocr_worker_when_file_is_present() {
        when(ocrWorker.extractTextStream("YmFzZTY0ZGF0YQ==", "application/pdf", "Extraia"))
                .thenReturn(Flux.just("resultado ocr"));

        StepVerifier.create(aiService.sendMessage("Extraia", "YmFzZTY0ZGF0YQ==", "application/pdf", "user-123"))
                .expectNext("resultado ocr")
                .verifyComplete();

        verify(ocrWorker).extractTextStream("YmFzZTY0ZGF0YQ==", "application/pdf", "Extraia");
        verifyNoInteractions(chatWorker, producerCreationWorker, routerWorker, flowStateService);
    }

    // --- Fluxo NONE ---

    @Test
    @DisplayName("Fluxo NONE: mensagem de cadastro deve ativar fluxo e ir para ProducerCreationWorker")
    void should_activate_flow_and_route_to_producer_worker_when_none_and_registration() {
        when(flowStateService.getFlow("user-123")).thenReturn(FlowState.NONE);
        when(routerWorker.isProducerRegistration("Quero criar um produtor")).thenReturn(Mono.just(true));
        when(producerCreationWorker.guide("Quero criar um produtor", "user-123"))
                .thenReturn(Flux.just("Qual é o nome?"));

        StepVerifier.create(aiService.sendMessage("Quero criar um produtor", null, null, "user-123"))
                .expectNext("Qual é o nome?")
                .verifyComplete();

        verify(flowStateService).setFlow("user-123", FlowState.REGISTRATION_ACTIVE);
        verify(producerCreationWorker).guide("Quero criar um produtor", "user-123");
        verifyNoInteractions(chatWorker);
    }

    @Test
    @DisplayName("Fluxo NONE: mensagem geral deve ir para ChatWorker sem ativar fluxo")
    void should_route_to_chat_worker_when_none_and_general() {
        when(flowStateService.getFlow("user-123")).thenReturn(FlowState.NONE);
        when(routerWorker.isProducerRegistration("Olá")).thenReturn(Mono.just(false));
        when(chatWorker.chat("Olá")).thenReturn(Flux.just("Olá! Como posso ajudar?"));

        StepVerifier.create(aiService.sendMessage("Olá", null, null, "user-123"))
                .expectNext("Olá! Como posso ajudar?")
                .verifyComplete();

        verify(flowStateService, never()).setFlow(any(), any());
        verifyNoInteractions(producerCreationWorker);
    }

    @Test
    @DisplayName("Fluxo NONE: fileBase64 vazio deve tratar como texto")
    void should_treat_empty_file_as_text() {
        when(flowStateService.getFlow("user-123")).thenReturn(FlowState.NONE);
        when(routerWorker.isProducerRegistration("Olá")).thenReturn(Mono.just(false));
        when(chatWorker.chat("Olá")).thenReturn(Flux.just("resposta chat"));

        StepVerifier.create(aiService.sendMessage("Olá", "", null, "user-123"))
                .expectNext("resposta chat")
                .verifyComplete();

        verifyNoInteractions(ocrWorker, producerCreationWorker);
    }

    // --- Fluxo REGISTRATION_ACTIVE ---

    @Test
    @DisplayName("Fluxo ATIVO: dado de cadastro (email) deve ir para ProducerCreationWorker")
    void should_route_to_producer_worker_when_active_and_registration_data() {
        when(flowStateService.getFlow("user-123")).thenReturn(FlowState.REGISTRATION_ACTIVE);
        when(routerWorker.classifyWithContext("guilherme@gmail.com"))
                .thenReturn(Mono.just(RouteDecision.REGISTRATION_DATA));
        when(producerCreationWorker.guide("guilherme@gmail.com", "user-123"))
                .thenReturn(Flux.just("Qual é o WhatsApp?"));

        StepVerifier.create(aiService.sendMessage("guilherme@gmail.com", null, null, "user-123"))
                .expectNext("Qual é o WhatsApp?")
                .verifyComplete();

        verify(flowStateService, never()).setFlow(any(), any());
        verifyNoInteractions(chatWorker);
    }

    @Test
    @DisplayName("Fluxo ATIVO: pergunta agrônomica deve ir para ChatWorker mantendo fluxo ativo")
    void should_route_to_chat_worker_when_active_and_general_keeping_flow() {
        when(flowStateService.getFlow("user-123")).thenReturn(FlowState.REGISTRATION_ACTIVE);
        when(routerWorker.classifyWithContext("o que é ferrugem asiática?"))
                .thenReturn(Mono.just(RouteDecision.GENERAL));
        when(chatWorker.chat("o que é ferrugem asiática?"))
                .thenReturn(Flux.just("Ferrugem asiática é..."));

        StepVerifier.create(aiService.sendMessage("o que é ferrugem asiática?", null, null, "user-123"))
                .expectNext("Ferrugem asiática é...")
                .verifyComplete();

        verify(flowStateService, never()).clearFlow(any());
        verify(flowStateService, never()).setFlow(any(), any());
        verifyNoInteractions(producerCreationWorker);
    }

    @Test
    @DisplayName("Fluxo ATIVO: PRODUCER_REGISTRATION deve continuar no ProducerCreationWorker")
    void should_route_to_producer_worker_when_active_and_new_registration_intent() {
        when(flowStateService.getFlow("user-123")).thenReturn(FlowState.REGISTRATION_ACTIVE);
        when(routerWorker.classifyWithContext("quero cadastrar outro produtor"))
                .thenReturn(Mono.just(RouteDecision.PRODUCER_REGISTRATION));
        when(producerCreationWorker.guide("quero cadastrar outro produtor", "user-123"))
                .thenReturn(Flux.just("Qual é o nome?"));

        StepVerifier.create(aiService.sendMessage("quero cadastrar outro produtor", null, null, "user-123"))
                .expectNext("Qual é o nome?")
                .verifyComplete();

        verifyNoInteractions(chatWorker);
    }
}
