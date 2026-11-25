package com.safralogic.backend.modules.ai.infrastructure.limit;

import java.time.Duration;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.safralogic.backend.modules.ai.application.port.AiUserQuotaPort;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.TimeMeter;

/**
 * Um balde por pessoa, pelo {@code sub} do token, no mesmo molde da cota do NDVI: Caffeine com prazo e teto
 * (o balde parado volta cheio ao ser recriado, o que só acontece depois de uma hora sem uso). Montado no
 * {@link AiLimitConfig}, que dá o relógio do sistema; o teste dá um relógio que anda sem esperar.
 */
public class BucketAiUserQuota implements AiUserQuotaPort {

    private static final Duration WINDOW = Duration.ofHours(1);
    private static final long MAX_BUCKETS = 100_000;

    private final int messagesPerHour;
    private final TimeMeter timeMeter;
    private final Cache<String, Bucket> buckets = Caffeine.newBuilder().expireAfterAccess(WINDOW)
            .maximumSize(MAX_BUCKETS).build();

    public BucketAiUserQuota(AiLimitProperties properties, TimeMeter timeMeter) {
        this.messagesPerHour = properties.messagesPerHourPerUser();
        this.timeMeter = timeMeter;
    }

    @Override
    public int messagesPerHour() {
        return messagesPerHour;
    }

    @Override
    public boolean tryConsume(String userId) {
        return buckets.get(userId, key -> Bucket.builder()
                .withCustomTimePrecision(timeMeter)
                .addLimit(limit -> limit.capacity(messagesPerHour).refillGreedy(messagesPerHour, WINDOW))
                .build()).tryConsume(1);
    }
}
