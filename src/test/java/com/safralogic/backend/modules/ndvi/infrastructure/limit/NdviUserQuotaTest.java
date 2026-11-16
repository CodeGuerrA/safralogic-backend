package com.safralogic.backend.modules.ndvi.infrastructure.limit;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NdviUserQuotaTest {

    @Test
    void requestsAreLimitedPerUser_notShared() {
        NdviUserQuota quota = new NdviUserQuota(2, 4);

        assertThat(quota.tryAcquireRequest("a")).isTrue();
        assertThat(quota.tryAcquireRequest("a")).isTrue();
        assertThat(quota.tryAcquireRequest("a")).isFalse();
        assertThat(quota.tryAcquireRequest("b")).isTrue();
    }

    @Test
    void readsInFlightAreCapped_andReleaseGivesTheSlotBack() {
        NdviUserQuota quota = new NdviUserQuota(20, 2);

        assertThat(quota.tryAcquireRead("a")).isTrue();
        assertThat(quota.tryAcquireRead("a")).isTrue();
        assertThat(quota.tryAcquireRead("a")).isFalse();
        assertThat(quota.tryAcquireRead("b")).isTrue();

        quota.releaseRead("a");

        assertThat(quota.tryAcquireRead("a")).isTrue();
    }

    @Test
    void releasingMoreThanAcquired_neverGoesNegative() {
        NdviUserQuota quota = new NdviUserQuota(20, 1);

        quota.releaseRead("a");
        quota.releaseRead("a");

        assertThat(quota.tryAcquireRead("a")).isTrue();
        assertThat(quota.tryAcquireRead("a")).isFalse();
    }
}
