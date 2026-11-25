package com.safralogic.backend.modules.ai.infrastructure.limit;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.infrastructure.limit.AiLimitProperties;

/** O limite do chat é por pessoa (o {@code sub} do token): uma não gasta a cota da outra. */
class BucketAiUserQuotaTest {

    @Test
    void tryConsume_afterTheLimit_isRefused() {
        BucketAiUserQuota quota = new BucketAiUserQuota(new AiLimitProperties(3));

        assertThat(quota.tryConsume("u1")).isTrue();
        assertThat(quota.tryConsume("u1")).isTrue();
        assertThat(quota.tryConsume("u1")).isTrue();
        assertThat(quota.tryConsume("u1")).isFalse();
    }

    @Test
    void tryConsume_anotherPerson_isNotAffected() {
        BucketAiUserQuota quota = new BucketAiUserQuota(new AiLimitProperties(1));
        quota.tryConsume("u1");

        assertThat(quota.tryConsume("u1")).isFalse();
        assertThat(quota.tryConsume("u2")).isTrue();
    }

    @Test
    void aiLimitProperties_withoutConfiguration_defaultsToSixtyMessagesPerHour() {
        assertThat(new AiLimitProperties(null).messagesPerHourPerUser()).isEqualTo(60);

        BucketAiUserQuota quota = new BucketAiUserQuota(new AiLimitProperties(null));
        for (int i = 0; i < 60; i++) {
            assertThat(quota.tryConsume("u1")).as("mensagem %d", i + 1).isTrue();
        }
        assertThat(quota.tryConsume("u1")).isFalse();
    }
}
