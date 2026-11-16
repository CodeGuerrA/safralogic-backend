package com.safralogic.backend.modules.reports.infrastructure.quota;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import io.github.bucket4j.TimeMeter;

/** Cota por usuário: 5 por minuto e 50 por dia, e um usuário não gasta a cota do outro. */
class BucketReportEmailQuotaAdapterTest {

    private final AtomicLong nanos = new AtomicLong();
    private final BucketReportEmailQuotaAdapter quota = new BucketReportEmailQuotaAdapter(new TimeMeter() {
        @Override
        public long currentTimeNanos() {
            return nanos.get();
        }

        @Override
        public boolean isWallClockBased() {
            return false;
        }
    });

    private void advance(long seconds) {
        nanos.addAndGet(TimeUnit.SECONDS.toNanos(seconds));
    }

    @Test
    void tryConsume_sixthSendInTheSameMinute_isRefused_withTheSecondsToWait() {
        for (int i = 0; i < 5; i++) {
            assertThat(quota.tryConsume("ana")).isZero();
        }

        long wait = quota.tryConsume("ana");

        assertThat(wait).isBetween(1L, 60L);
    }

    @Test
    void tryConsume_theFiftyFirstSendOfTheDay_isRefused_forTheSameUser_butNotForAnother() {
        // 10 lotes de 5, um por minuto (o limite do minuto não atrapalha): 50 envios no dia.
        for (int batch = 0; batch < 10; batch++) {
            for (int i = 0; i < 5; i++) {
                assertThat(quota.tryConsume("ana")).isZero();
            }
            advance(61);
        }

        long wait = quota.tryConsume("ana");

        assertThat(wait).isGreaterThan(60L);
        assertThat(quota.tryConsume("bia")).isZero();
    }

    @Test
    void tryConsume_afterAMinute_theMinuteQuotaComesBack() {
        for (int i = 0; i < 5; i++) {
            quota.tryConsume("ana");
        }
        advance(61);

        assertThat(quota.tryConsume("ana")).isZero();
    }
}
