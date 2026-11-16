package com.safralogic.backend.modules.reports.infrastructure.quota;

import java.time.Duration;

import org.springframework.stereotype.Component;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.safralogic.backend.modules.reports.domain.port.ReportEmailQuotaPort;

import com.safralogic.backend.shared.util.RetryAfter;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.TimeMeter;

/**
 * Cota por usuário (o {@code sub} do token) com Bucket4j em memória: dois limites no mesmo balde, 5 por minuto
 * e 50 por dia (nota rate-limiting-and-resilience, "operação pesada"). Os baldes ficam num Caffeine com prazo e
 * teto, como no filtro por IP.
 *
 * <p>Decisão registrada: o limite é por instância e zera no reinício. O projeto roda com uma instância só
 * (docker-compose.yml, sem {@code replicas}) e não tem Bucket4j sobre Redis (o pom só tem o
 * {@code bucket4j-core}; o filtro por IP também é em memória). Com a segunda instância, troca-se este adaptador
 * por um sobre o Redis sem mudar quem chama, pela {@link ReportEmailQuotaPort}.
 */
@Component
public class BucketReportEmailQuotaAdapter implements ReportEmailQuotaPort {

    private final TimeMeter timeMeter;
    private final Cache<String, Bucket> buckets = Caffeine.newBuilder()
            .expireAfterAccess(Duration.ofDays(1).plusHours(1))
            .maximumSize(100_000)
            .build();

    public BucketReportEmailQuotaAdapter() {
        this(TimeMeter.SYSTEM_MILLISECONDS);
    }

    /** O relógio entra de fora só para o teste andar o dia sem esperar. */
    BucketReportEmailQuotaAdapter(TimeMeter timeMeter) {
        this.timeMeter = timeMeter;
    }

    @Override
    public long tryConsume(String userId) {
        ConsumptionProbe probe = bucketOf(userId).tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            return 0;
        }
        return RetryAfter.seconds(Duration.ofNanos(probe.getNanosToWaitForRefill()));
    }

    private Bucket bucketOf(String userId) {
        return buckets.get(userId, key -> Bucket.builder()
                .withCustomTimePrecision(timeMeter)
                .addLimit(limit -> limit.capacity(ReportEmailQuotaPort.PER_MINUTE).refillGreedy(ReportEmailQuotaPort.PER_MINUTE, Duration.ofMinutes(1))
                        .id("minute"))
                .addLimit(limit -> limit.capacity(ReportEmailQuotaPort.PER_DAY).refillGreedy(ReportEmailQuotaPort.PER_DAY, Duration.ofDays(1)).id("day"))
                .build());
    }
}
