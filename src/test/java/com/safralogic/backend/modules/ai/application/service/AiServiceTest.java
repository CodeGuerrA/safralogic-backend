package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.ai.application.worker.agronomy.SimpleAgroWorker;
import com.safralogic.backend.modules.ai.application.worker.core.RouterWorker;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@ExtendWith(MockitoExtension.class)
class AiServiceTest {

    @Mock
    private FlowStateService flowStateService;
    @Mock
    private RouterWorker routerWorker;
    @Mock
    private SimpleAgroWorker simpleAgroWorker;

    @InjectMocks
    private AiService service;

    /** A mensagem pode trazer CPF/CNPJ do cadastro de produtor: não vai para o stdout. */
    @Test
    void sendMessage_doesNotPrintTheUserMessageToStdout() {
        String message = "cadastre o produtor João, CPF 123.456.789-09";
        when(flowStateService.getFlow("kc-dono")).thenReturn(FlowState.NONE);
        when(routerWorker.classifyIntent(any(), any())).thenReturn(Mono.just(RouteDecision.SIMPLE_AGRO));
        when(simpleAgroWorker.query(any(), any())).thenReturn(Flux.just("ok"));

        PrintStream original = System.out;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        System.setOut(new PrintStream(captured, true));
        try {
            service.sendMessage(message, null, null, "kc-dono").collectList().block();
        } finally {
            System.setOut(original);
        }

        assertThat(captured.toString()).doesNotContain("123.456.789-09").doesNotContain("DEBUG AI");
    }
}
