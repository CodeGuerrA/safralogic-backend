package com.safralogic.backend.modules.ai.infrastructure.limit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.infrastructure.limit.AiLimitProperties;

import io.github.bucket4j.TimeMeter;

/** O limite do chat é por pessoa (o {@code sub} do token): uma não gasta a cota da outra. */
class BucketAiUserQuotaTest {

    @Test
    void tryConsume_afterTheLimit_isRefused() {
        BucketAiUserQuota quota = new BucketAiUserQuota(new AiLimitProperties(3), TimeMeter.SYSTEM_MILLISECONDS);

        assertThat(quota.tryConsume("u1")).isTrue();
        assertThat(quota.tryConsume("u1")).isTrue();
        assertThat(quota.tryConsume("u1")).isTrue();
        assertThat(quota.tryConsume("u1")).isFalse();
    }

    @Test
    void tryConsume_anotherPerson_isNotAffected() {
        BucketAiUserQuota quota = new BucketAiUserQuota(new AiLimitProperties(1), TimeMeter.SYSTEM_MILLISECONDS);
        quota.tryConsume("u1");

        assertThat(quota.tryConsume("u1")).isFalse();
        assertThat(quota.tryConsume("u2")).isTrue();
    }

    @Test
    void aiLimitProperties_withoutConfiguration_defaultsToSixtyMessagesPerHour() {
        assertThat(new AiLimitProperties(null).messagesPerHourPerUser()).isEqualTo(60);

        BucketAiUserQuota quota = new BucketAiUserQuota(new AiLimitProperties(null), TimeMeter.SYSTEM_MILLISECONDS);
        for (int i = 0; i < 60; i++) {
            assertThat(quota.tryConsume("u1")).as("mensagem %d", i + 1).isTrue();
        }
        assertThat(quota.tryConsume("u1")).isFalse();
    }

    /** Relógio de mentira: o teste anda o tempo sem esperar. */
    private static final class FakeTimeMeter implements TimeMeter {
        private long nanos;

        void advance(Duration duration) {
            nanos += duration.toNanos();
        }

        @Override
        public long currentTimeNanos() {
            return nanos;
        }

        @Override
        public boolean isWallClockBased() {
            return false;
        }
    }

    @Test
    void tryConsume_afterTheLimit_refillsOneMessagePerMinuteInsteadOfResettingHourly() {
        FakeTimeMeter clock = new FakeTimeMeter();
        BucketAiUserQuota quota = new BucketAiUserQuota(new AiLimitProperties(60), clock);
        for (int i = 0; i < 60; i++) {
            quota.tryConsume("u1");
        }
        assertThat(quota.tryConsume("u1")).isFalse();

        clock.advance(Duration.ofSeconds(59));
        assertThat(quota.tryConsume("u1")).as("antes de 1 minuto").isFalse();

        clock.advance(Duration.ofSeconds(1));
        assertThat(quota.tryConsume("u1")).as("1 minuto depois, 1 mensagem").isTrue();
        assertThat(quota.tryConsume("u1")).as("e só 1").isFalse();

        clock.advance(Duration.ofMinutes(5));
        for (int i = 0; i < 5; i++) {
            assertThat(quota.tryConsume("u1")).as("5 minutos, mensagem %d", i + 1).isTrue();
        }
        assertThat(quota.tryConsume("u1")).isFalse();
    }
}
