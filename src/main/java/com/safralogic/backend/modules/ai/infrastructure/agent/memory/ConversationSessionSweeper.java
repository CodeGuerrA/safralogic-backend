package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

import org.springframework.ai.session.SessionService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Apaga as conversas vencidas. O Spring AI não varre sozinho ("Sessions are not swept automatically"), e sem isso
 * o log de cada usuário ficaria no servidor para sempre.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class ConversationSessionSweeper {

    private final SessionService sessionService;
    private final Clock clock;

    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
    void sweep() {
        int deleted = sessionService.deleteExpiredSessions(Instant.now(clock));
        if (deleted > 0) {
            log.debug("Conversas do assistente vencidas apagadas: {}", deleted);
        }
    }
}
