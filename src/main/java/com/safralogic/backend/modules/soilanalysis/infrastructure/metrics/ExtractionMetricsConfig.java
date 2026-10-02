package com.safralogic.backend.modules.soilanalysis.infrastructure.metrics;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.config.MeterFilter;
import io.micrometer.core.instrument.config.MeterFilterReply;
import lombok.extern.slf4j.Slf4j;

/**
 * Trava de cardinalidade da tag "lab" (EXT-10), como a documentação do Micrometer
 * recomenda para entrada não validada: passados 50 laboratórios distintos, os novos não
 * viram série — e o log diz isso, para ninguém achar que o laboratório sumiu.
 */
@Slf4j
@Configuration
public class ExtractionMetricsConfig {

    static final int MAX_LABS = 50;

    @Bean
    public MeterFilter extractionLabCardinalityGuard() {
        return MeterFilter.maximumAllowableTags(MicrometerExtractionMetricsAdapter.EXTRACTION, "lab", MAX_LABS,
                denyAndWarn());
    }

    @Bean
    public MeterFilter extractionLayersLabCardinalityGuard() {
        return MeterFilter.maximumAllowableTags(MicrometerExtractionMetricsAdapter.LAYERS, "lab", MAX_LABS,
                denyAndWarn());
    }

    /** As mesmas travas, para aplicar num registro fora do Spring (testes). */
    static List<MeterFilter> labCardinalityGuards() {
        ExtractionMetricsConfig config = new ExtractionMetricsConfig();
        return List.of(config.extractionLabCardinalityGuard(), config.extractionLayersLabCardinalityGuard());
    }

    private static MeterFilter denyAndWarn() {
        return new MeterFilter() {
            @Override
            public MeterFilterReply accept(Meter.Id id) {
                log.warn("Limite de {} laboratórios nas métricas da extração: {} fica sem série própria",
                        MAX_LABS, id.getTag("lab"));
                return MeterFilterReply.DENY;
            }
        };
    }
}
