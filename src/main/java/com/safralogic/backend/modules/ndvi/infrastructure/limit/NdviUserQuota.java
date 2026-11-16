package com.safralogic.backend.modules.ndvi.infrastructure.limit;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.safralogic.backend.modules.ndvi.domain.port.UserQuotaPort;

import io.github.bucket4j.Bucket;

/**
 * Cota por usuário: um balde de pedidos por minuto e um teto de leituras em voo, ambos pelo {@code sub} do
 * token. O filtro de IP da plataforma não serve aqui: atrás do proxy todos os usuários podem vir do mesmo
 * endereço, e o provedor é compartilhado.
 *
 * <p>Os baldes ficam num Caffeine com prazo e teto (mesmo padrão do RateLimitingFilter); as leituras em voo,
 * num mapa que remove a linha quando o contador volta a zero.
 */
public class NdviUserQuota implements UserQuotaPort {

    private static final Duration IDLE_BUCKET_EXPIRY = Duration.ofMinutes(10);
    private static final long MAX_BUCKETS = 100_000;

    private final int requestsPerMinute;
    private final int maxReadsInFlight;
    private final Cache<String, Bucket> buckets = Caffeine.newBuilder().expireAfterAccess(IDLE_BUCKET_EXPIRY)
            .maximumSize(MAX_BUCKETS).build();
    private final ConcurrentHashMap<String, AtomicInteger> readsInFlight = new ConcurrentHashMap<>();

    public NdviUserQuota(int requestsPerMinute, int maxReadsInFlight) {
        this.requestsPerMinute = requestsPerMinute;
        this.maxReadsInFlight = maxReadsInFlight;
    }

    @Override
    public boolean tryAcquireRequest(String userId) {
        return buckets.get(userId, k -> Bucket.builder()
                .addLimit(l -> l.capacity(requestsPerMinute).refillGreedy(requestsPerMinute, Duration.ofMinutes(1)))
                .build()).tryConsume(1);
    }

    @Override
    public boolean tryAcquireRead(String userId) {
        boolean[] granted = { false };
        readsInFlight.compute(userId, (k, current) -> {
            int value = current == null ? 0 : current.get();
            if (value >= maxReadsInFlight) {
                return current;
            }
            granted[0] = true;
            return new AtomicInteger(value + 1);
        });
        return granted[0];
    }

    @Override
    public void releaseRead(String userId) {
        readsInFlight.compute(userId, (k, current) -> {
            if (current == null || current.decrementAndGet() <= 0) {
                return null;
            }
            return current;
        });
    }
}
