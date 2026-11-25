package com.safralogic.backend.modules.ai.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.application.service.AiService;
import com.safralogic.backend.modules.ai.infrastructure.limit.AiLimitProperties;
import com.safralogic.backend.modules.ai.infrastructure.limit.BucketAiUserQuota;

import reactor.core.publisher.Flux;

import io.github.bucket4j.TimeMeter;

class AiChatFacadeImplTest {

    private final AiService service = mock(AiService.class);
    private final AiChatFacadeImpl facade = new AiChatFacadeImpl(service, new BucketAiUserQuota(new AiLimitProperties(null), TimeMeter.SYSTEM_MILLISECONDS));

    @Test
    void sendMessage_anyMessage_delegatesToTheChatService() {
        when(service.sendMessage("oi", null, null, "u1")).thenReturn(Flux.just("ok"));

        assertThat(facade.sendMessage("oi", null, null, "u1").collectList().block()).containsExactly("ok");
    }

    @Test
    void resume_anyUser_delegatesToTheChatService() {
        when(service.resume("u1")).thenReturn(Flux.just("ok"));

        assertThat(facade.resume("u1").collectList().block()).containsExactly("ok");
    }

    @Test
    void discard_anyUser_delegatesToTheChatService() {
        when(service.discard("u1")).thenReturn(Flux.just("ok"));

        assertThat(facade.discard("u1").collectList().block()).containsExactly("ok");
        verify(service).discard("u1");
    }
}
