package com.safralogic.backend.modules.soilanalysis.infrastructure.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

/**
 * Métricas da extração (EXT-10): contagem por status, laboratório e modelo, tempo, e as
 * camadas por status de conferência — de onde sai a taxa de DIVERGENT/OUT_OF_RANGE.
 */
class MicrometerExtractionMetricsAdapterTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final MicrometerExtractionMetricsAdapter adapter = new MicrometerExtractionMetricsAdapter(registry);

    @Test
    void success_countsTheExtractionTheTimeAndEachLayerStatus() {
        adapter.recordSuccess("UNISC / Central Analítica", "claude-sonnet",
                List.of(ConsistencyStatus.OK, ConsistencyStatus.DIVERGENT, ConsistencyStatus.OK),
                Duration.ofSeconds(12));

        assertThat(registry.get("soil.extraction").tags("status", "extracted", "lab", "UNISC / Central Analítica",
                "model", "claude-sonnet").counter().count()).isEqualTo(1);
        assertThat(registry.get("soil.extraction.duration").tags("status", "extracted", "model", "claude-sonnet")
                .timer().totalTime(java.util.concurrent.TimeUnit.SECONDS)).isEqualTo(12);
        assertThat(registry.get("soil.extraction.layers").tags("consistency", "ok").counter().count()).isEqualTo(2);
        assertThat(registry.get("soil.extraction.layers").tags("consistency", "divergent").counter().count())
                .isEqualTo(1);
    }

    @Test
    void failure_countsWithoutLab() {
        adapter.recordFailure("claude-sonnet", Duration.ofSeconds(3));

        assertThat(registry.get("soil.extraction").tags("status", "failed", "lab", "desconhecido").counter().count())
                .isEqualTo(1);
    }

    /* O nome vem do laudo, lido pela IA: sem normalizar, cada grafia vira uma série nova. */
    @Test
    void labName_isNormalizedForTheTag() {
        assertThat(MicrometerExtractionMetricsAdapter.labTag("  UNISC   /  Central  ")).isEqualTo("UNISC / Central");
        assertThat(MicrometerExtractionMetricsAdapter.labTag(null)).isEqualTo("desconhecido");
        assertThat(MicrometerExtractionMetricsAdapter.labTag("   ")).isEqualTo("desconhecido");
        assertThat(MicrometerExtractionMetricsAdapter.labTag("x".repeat(80))).hasSize(60);
    }

    @Test
    void nullModel_isUnknown() {
        adapter.recordFailure(null, Duration.ofSeconds(1));

        assertThat(registry.get("soil.extraction").tags("model", "desconhecido").counter().count()).isEqualTo(1);
    }

    /* A trava de cardinalidade: depois de 50 laboratórios, os novos não viram série. */
    @Test
    void cardinalityGuard_capsTheLabTag() {
        SimpleMeterRegistry guarded = new SimpleMeterRegistry();
        ExtractionMetricsConfig.labCardinalityGuards().forEach(filter -> guarded.config().meterFilter(filter));
        MicrometerExtractionMetricsAdapter guardedAdapter = new MicrometerExtractionMetricsAdapter(guarded);

        for (int i = 0; i < 60; i++) {
            guardedAdapter.recordSuccess("Lab " + i, "m", List.of(ConsistencyStatus.OK), Duration.ofSeconds(1));
        }

        assertThat(guarded.find("soil.extraction").counters()).hasSize(ExtractionMetricsConfig.MAX_LABS);
        assertThat(guarded.find("soil.extraction.layers").counters()).hasSize(ExtractionMetricsConfig.MAX_LABS);
    }
}
