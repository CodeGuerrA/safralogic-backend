package com.safralogic.backend.modules.ai.infrastructure.limit;

import java.time.Duration;

import org.springframework.stereotype.Component;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.safralogic.backend.modules.ai.application.port.AiUserQuotaPort;
import com.safralogic.backend.modules.ai.infrastructure.agent.config.AiLimitProperties;

import io.github.bucket4j.Bucket;

/**
 * Um balde por pessoa, pelo {@code sub} do token, no mesmo molde da cota do NDVI: Caffeine com prazo e teto
 * (o balde parado volta cheio ao ser recriado, o que só acontece depois de uma hora sem uso).
 */
@Component
public class BucketAiUserQuota implements AiUserQuotaPort {

    private static final Duration WINDOW = Duration.ofHours(1);
    private static final long MAX_BUCKETS = 100_000;

    private final int messagesPerHour;
    private final Cache<String, Bucket> buckets = Caffeine.newBuilder().expireAfterAccess(WINDOW)
            .maximumSize(MAX_BUCKETS).build();

    public BucketAiUserQuota(AiLimitProperties properties) {
        this.messagesPerHour = properties.messagesPerHourPerUser();
    }

    @Override
    public int messagesPerHour() {
        return messagesPerHour;
    }

    @Override
    public boolean tryConsume(String userId) {
        return buckets.get(userId, key -> Bucket.builder()
                .addLimit(limit -> limit.capacity(messagesPerHour).refillGreedy(messagesPerHour, WINDOW))
                .build()).tryConsume(1);
    }
}
