package com.safralogic.backend.modules.ai.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.application.port.AiUserQuotaPort;
import com.safralogic.backend.modules.ai.application.service.AiService;
import com.safralogic.backend.modules.ai.infrastructure.limit.AiLimitProperties;
import com.safralogic.backend.modules.ai.infrastructure.limit.BucketAiUserQuota;

import reactor.core.publisher.Flux;

import io.github.bucket4j.TimeMeter;

/**
 * O limite por pessoa vale na entrada da fachada, antes de qualquer modelo: a mensagem recusada não chega ao
 * serviço do chat (portanto nem ao roteador, ao leitor de anexo ou a um especialista). A recusa sai pelo mesmo
 * caminho dos outros erros do chat: texto e "pronto".
 */
class AiChatFacadeImplQuotaTest {

    private static final String LIMIT_MESSAGE = "Você chegou ao limite de 60 mensagens por hora no assistente. "
            + "Tente de novo em alguns minutos.";
    private static final String DONE = "{\"event\":\"done\"}";

    private final AiService service = mock(AiService.class);

    /** Cota que sempre recusa, anunciando 60 por hora. */
    private static final class RefusingQuota implements AiUserQuotaPort {
        @Override
        public boolean tryConsume(String userId) {
            return false;
        }

        @Override
        public int messagesPerHour() {
            return 60;
        }
    }

    private AiChatFacadeImpl facadeWith(AiUserQuotaPort quota) {
        when(service.sendMessage(any(), any(), any(), any())).thenReturn(Flux.just("ok"));
        return new AiChatFacadeImpl(service, quota);
    }

    @Test
    void sendMessage_sixtyFirstMessageOfThePerson_isRefusedWithoutReachingTheChatService() {
        AiChatFacadeImpl facade = facadeWith(new BucketAiUserQuota(new AiLimitProperties(60), TimeMeter.SYSTEM_MILLISECONDS));
        for (int i = 0; i < 60; i++) {
            facade.sendMessage("oi", null, null, "u1").collectList().block();
        }
        verify(service, times(60)).sendMessage(any(), any(), any(), any());

        List<String> sixtyFirst = facade.sendMessage("oi", null, null, "u1").collectList().block();

        assertThat(sixtyFirst).containsExactly(LIMIT_MESSAGE, DONE);
        verify(service, times(60)).sendMessage(any(), any(), any(), any());
    }

    @Test
    void sendMessage_anotherPersonAfterTheLimit_isAnsweredNormally() {
        AiChatFacadeImpl facade = facadeWith(new BucketAiUserQuota(new AiLimitProperties(1), TimeMeter.SYSTEM_MILLISECONDS));
        facade.sendMessage("oi", null, null, "u1").collectList().block();
        String refusal = "Você chegou ao limite de 1 mensagens por hora no assistente. "
                + "Tente de novo em alguns minutos.";
        assertThat(facade.sendMessage("oi", null, null, "u1").collectList().block()).contains(refusal);

        List<String> other = facade.sendMessage("oi", null, null, "u2").collectList().block();

        assertThat(other).contains("ok").doesNotContain(refusal);
    }

    @Test
    void sendMessage_attachmentOverTheLimit_doesNotReachTheChatService() {
        AiChatFacadeImpl facade = new AiChatFacadeImpl(service, new RefusingQuota());

        List<String> out = facade.sendMessage("", "JVBERi0=", "application/pdf", "u1").collectList().block();

        assertThat(out).containsExactly(LIMIT_MESSAGE, DONE);
        verifyNoInteractions(service);
    }

    @Test
    void resume_overTheLimit_doesNotReachTheChatService() {
        AiChatFacadeImpl facade = new AiChatFacadeImpl(service, new RefusingQuota());

        List<String> out = facade.resume("u1").collectList().block();

        assertThat(out).containsExactly(LIMIT_MESSAGE, DONE);
        verifyNoInteractions(service);
    }

    @Test
    void discard_overTheLimit_stillWorks_becauseItCallsNoModel() {
        AiChatFacadeImpl facade = new AiChatFacadeImpl(service, new RefusingQuota());
        when(service.discard("u1")).thenReturn(Flux.just("Tarefa descartada.", DONE));

        List<String> out = facade.discard("u1").collectList().block();

        assertThat(out).containsExactly("Tarefa descartada.", DONE);
        verify(service, never()).sendMessage(any(), any(), any(), any());
    }
}
