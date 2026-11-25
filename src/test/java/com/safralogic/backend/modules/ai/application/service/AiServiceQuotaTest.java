package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.application.port.AiUserQuotaPort;
import com.safralogic.backend.modules.ai.application.port.AttachmentReader;
import com.safralogic.backend.modules.ai.application.port.IntentClassifier;
import com.safralogic.backend.modules.ai.application.port.Specialist;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;
import com.safralogic.backend.modules.ai.infrastructure.agent.config.AiLimitProperties;
import com.safralogic.backend.modules.ai.infrastructure.limit.BucketAiUserQuota;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * O limite por pessoa vale antes de qualquer modelo: a mensagem recusada não chama o roteador, o anexo não chama o
 * leitor e nenhum especialista responde. A recusa sai pelo mesmo caminho dos outros erros do chat: texto e "pronto".
 */
class AiServiceQuotaTest {

    private static final String LIMIT_MESSAGE = "Você chegou ao limite de 60 mensagens por hora no assistente. "
            + "Tente de novo em alguns minutos.";
    private static final String DONE = "{\"event\":\"done\"}";

    private final AtomicInteger specialistCalls = new AtomicInteger();
    private FlowStateService flowStateService;
    private IntentClassifier classifier;
    private AttachmentReader attachmentReader;

    @BeforeEach
    void setUp() {
        flowStateService = mock(FlowStateService.class);
        classifier = mock(IntentClassifier.class);
        attachmentReader = mock(AttachmentReader.class);
        when(flowStateService.getFlow(any())).thenReturn(FlowState.NONE);
        when(classifier.classify(any(), any(), any(), any())).thenReturn(Mono.just(RouteDecision.SIMPLE_AGRO));
    }

    private AiService serviceWith(AiUserQuotaPort quota) {
        Specialist general = new Specialist() {
            @Override
            public RouteDecision route() {
                return RouteDecision.SIMPLE_AGRO;
            }

            @Override
            public FlowState flow() {
                return FlowState.SIMPLE_AGRO_ACTIVE;
            }

            @Override
            public Flux<String> answer(String message, String userId) {
                specialistCalls.incrementAndGet();
                return Flux.just("ok");
            }
        };
        return AiServiceFixtures.aiService(attachmentReader, flowStateService, classifier,
                new RefusalHandback((conversationId, marker) -> {
                }), AiServiceTest.idleSuspendedTasks(), List.of(general), quota);
    }

    @Test
    void sendMessage_sixtyFirstMessageOfThePerson_isRefusedWithoutCallingTheRouter() {
        AiService service = serviceWith(new BucketAiUserQuota(new AiLimitProperties(60)));
        for (int i = 0; i < 60; i++) {
            service.sendMessage("oi", null, null, "u1").collectList().block();
        }
        verify(classifier, times(60)).classify(any(), any(), any(), any());

        List<String> sixtyFirst = service.sendMessage("oi", null, null, "u1").collectList().block();

        assertThat(sixtyFirst).containsExactly(LIMIT_MESSAGE, DONE);
        verify(classifier, times(60)).classify(any(), any(), any(), any());
        assertThat(specialistCalls).hasValue(60);
    }

    @Test
    void sendMessage_anotherPersonAfterTheLimit_isAnsweredNormally() {
        AiService service = serviceWith(new BucketAiUserQuota(new AiLimitProperties(1)));
        service.sendMessage("oi", null, null, "u1").collectList().block();
        String refusal = "Você chegou ao limite de 1 mensagens por hora no assistente. "
                + "Tente de novo em alguns minutos.";
        assertThat(service.sendMessage("oi", null, null, "u1").collectList().block()).contains(refusal);

        List<String> other = service.sendMessage("oi", null, null, "u2").collectList().block();

        assertThat(other).contains("ok").doesNotContain(refusal);
    }

    @Test
    void sendMessage_attachmentOverTheLimit_doesNotReachTheReader() {
        AiService service = serviceWith(userId -> false);

        List<String> out = service.sendMessage("", "JVBERi0=", "application/pdf", "u1").collectList().block();

        assertThat(out).containsExactly(LIMIT_MESSAGE, DONE);
        verifyNoInteractions(attachmentReader);
    }

    @Test
    void resume_overTheLimit_doesNotCallAnySpecialist() {
        AiService service = serviceWith(userId -> false);

        List<String> out = service.resume("u1").collectList().block();

        assertThat(out).containsExactly(LIMIT_MESSAGE, DONE);
        assertThat(specialistCalls).hasValue(0);
    }

    @Test
    void discard_overTheLimit_stillWorks_becauseItCallsNoModel() {
        AiService service = serviceWith(userId -> false);

        List<String> out = service.discard("u1").collectList().block();

        assertThat(out).containsExactly(AiService.DISCARDED, DONE);
        verify(classifier, never()).classify(any(), any(), any(), any());
    }
}
