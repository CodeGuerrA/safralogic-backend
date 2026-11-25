package com.safralogic.backend.modules.reports.infrastructure.idempotency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import tools.jackson.databind.json.JsonMapper;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailDelivery;
import com.safralogic.backend.modules.reports.domain.port.ReportEmailIdempotencyPort.Claim;

/**
 * Contrato da chave de idempotência contra um Redis de verdade (o do ambiente de desenvolvimento, em
 * REDIS_HOST/REDIS_PORT; o projeto não tem Testcontainers). Sem Redis alcançável, os casos são ignorados. Cada
 * caso usa um usuário só dele e apaga as chaves no fim.
 */
class RedisReportEmailIdempotencyAdapterTest {

    private static final String KEY = "chave-de-teste-1";
    private static final ReportEmailDelivery DELIVERY = new ReportEmailDelivery("João Batista", "joao@fazenda.com");

    private LettuceConnectionFactory factory;
    private StringRedisTemplate redis;
    private RedisReportEmailIdempotencyAdapter adapter;
    private String user;

    @BeforeEach
    void connect() {
        String host = System.getenv().getOrDefault("REDIS_HOST", "localhost");
        int port = Integer.parseInt(System.getenv().getOrDefault("REDIS_PORT", "6382"));
        factory = new LettuceConnectionFactory(new RedisStandaloneConfiguration(host, port));
        factory.afterPropertiesSet();
        redis = new StringRedisTemplate(factory);
        redis.afterPropertiesSet();
        boolean reachable;
        try {
            reachable = "PONG".equalsIgnoreCase(redis.execute((org.springframework.data.redis.core.RedisCallback<String>) c -> c.ping()));
        } catch (RuntimeException e) {
            reachable = false;
        }
        assumeTrue(reachable, "Redis indisponível em " + host + ":" + port);
        adapter = new RedisReportEmailIdempotencyAdapter(redis, JsonMapper.builder().build());
        user = "teste-" + UUID.randomUUID();
    }

    @AfterEach
    void cleanUp() {
        if (redis != null && user != null) {
            var keys = redis.keys("report-email:idempotency:" + user + ":*");
            if (keys != null && !keys.isEmpty()) {
                redis.delete(keys);
            }
        }
        if (factory != null) {
            factory.destroy();
        }
    }

    @Test
    void claim_theFirstTime_startsAndHoldsTheKeyForTwoMinutes() {
        assertThat(adapter.claim(user, 7L, KEY, "hash-a")).isEqualTo(Claim.STARTED);

        Long ttl = redis.getExpire("report-email:idempotency:" + user + ":7:" + KEY);
        assertThat(ttl).isBetween(100L, 120L);
    }

    @Test
    void claim_whileTheFirstIsStillSending_isInProgress() {
        adapter.claim(user, 7L, KEY, "hash-a");

        assertThat(adapter.claim(user, 7L, KEY, "hash-a")).isEqualTo(Claim.IN_PROGRESS);
        assertThat(adapter.previousResult(user, 7L, KEY)).isEmpty();
    }

    @Test
    void claim_afterComplete_isAlreadySent_withTheSameResult_andTheKeyLastsTwentyFourHours() {
        adapter.claim(user, 7L, KEY, "hash-a");
        adapter.complete(user, 7L, KEY, "hash-a", DELIVERY);

        assertThat(adapter.claim(user, 7L, KEY, "hash-a")).isEqualTo(Claim.ALREADY_SENT);
        assertThat(adapter.previousResult(user, 7L, KEY)).contains(DELIVERY);
        assertThat(redis.getExpire("report-email:idempotency:" + user + ":7:" + KEY))
                .isBetween(Duration.ofHours(23).toSeconds(), Duration.ofHours(24).toSeconds());
    }

    @Test
    void claim_withAnotherBody_isADifferentRequest_whetherTheFirstIsSendingOrDone() {
        adapter.claim(user, 7L, KEY, "hash-a");
        assertThat(adapter.claim(user, 7L, KEY, "hash-b")).isEqualTo(Claim.DIFFERENT_REQUEST);

        adapter.complete(user, 7L, KEY, "hash-a", DELIVERY);
        assertThat(adapter.claim(user, 7L, KEY, "hash-b")).isEqualTo(Claim.DIFFERENT_REQUEST);
    }

    @Test
    void claim_afterRelease_startsAgain() {
        adapter.claim(user, 7L, KEY, "hash-a");
        adapter.release(user, 7L, KEY);

        assertThat(adapter.claim(user, 7L, KEY, "hash-b")).isEqualTo(Claim.STARTED);
    }

    @Test
    void claim_theSameKeyOfAnotherUserOrReport_doesNotCollide() {
        adapter.claim(user, 7L, KEY, "hash-a");

        assertThat(adapter.claim(user, 8L, KEY, "hash-a")).isEqualTo(Claim.STARTED);
        assertThat(adapter.claim(user + "-outro", 7L, KEY, "hash-a")).isEqualTo(Claim.STARTED);
        redis.delete(redis.keys("report-email:idempotency:" + user + "-outro:*"));
    }

    @Test
    void claim_manyAtTheSameTime_letsExactlyOneStart() throws Exception {
        int threads = 16;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Claim>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            Callable<Claim> task = () -> {
                go.await();
                return adapter.claim(user, 7L, KEY, "hash-a");
            };
            results.add(pool.submit(task));
        }
        go.countDown();
        List<Claim> claims = new ArrayList<>();
        for (Future<Claim> result : results) {
            claims.add(result.get());
        }
        pool.shutdown();

        assertThat(claims).filteredOn(c -> c == Claim.STARTED).hasSize(1);
        assertThat(claims).filteredOn(c -> c == Claim.IN_PROGRESS).hasSize(threads - 1);
    }
}
