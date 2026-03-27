package com.safralogic.backend.modules.ai.application.worker;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;

import com.safralogic.backend.modules.ai.application.service.FlowStateService;

import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("unchecked")
class ProducerCreationWorkerTest {

    @Mock private ChatClient toolsAgent;
    @Mock private FlowStateService flowStateService;
    @Mock private ChatClient.ChatClientRequestSpec requestSpec;
    @Mock private ChatClient.StreamResponseSpec streamSpec;

    private ProducerCreationWorker worker;

    @BeforeEach
    void setUp() {
        worker = new ProducerCreationWorker(toolsAgent, flowStateService);
    }

    @Test
    @DisplayName("Deve propagar chunks da resposta normalmente sem limpar fluxo")
    void should_stream_response_chunks_without_clearing_flow() {
        when(toolsAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.advisors(any(Consumer.class))).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("Qual é o e-mail?"));

        StepVerifier.create(worker.guide("nome do produtor", "user-1"))
                .expectNext("Qual é o e-mail?")
                .verifyComplete();

        verify(flowStateService, never()).clearFlow(any());
    }

    @Test
    @DisplayName("Deve limpar fluxo quando resposta contém 'cadastrado com sucesso'")
    void should_clear_flow_on_success_message() {
        when(toolsAgent.prompt()).thenReturn(requestSpec);
        when(requestSpec.advisors(any(Consumer.class))).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(
                Flux.just("✅ Produtor João", " cadastrado com sucesso!"));

        StepVerifier.create(worker.guide("12345678909", "user-1"))
                .expectNext("✅ Produtor João")
                .expectNext(" cadastrado com sucesso!")
                .verifyComplete();

        verify(flowStateService).clearFlow("user-1");
    }
}
