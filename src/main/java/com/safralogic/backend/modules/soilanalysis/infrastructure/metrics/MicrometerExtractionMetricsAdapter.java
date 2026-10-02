package com.safralogic.backend.modules.soilanalysis.infrastructure.metrics;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.port.ExtractionMetricsPort;

import io.micrometer.core.instrument.MeterRegistry;

/**
 * Métricas da extração no Micrometer (EXT-10):
 * - soil.extraction {status, lab, model}: quantas leituras deram certo ou falharam;
 * - soil.extraction.duration {status, model}: quanto demorou;
 * - soil.extraction.layers {lab, model, consistency}: camadas por status de conferência,
 *   de onde sai a taxa de DIVERGENT e OUT_OF_RANGE por laboratório e por modelo.
 * Os tokens de cada chamada ao modelo já saem na gen_ai.client.token.usage do Spring AI.
 */
@Component
public class MicrometerExtractionMetricsAdapter implements ExtractionMetricsPort {

    static final String EXTRACTION = "soil.extraction";
    static final String DURATION = "soil.extraction.duration";
    static final String LAYERS = "soil.extraction.layers";
    private static final String UNKNOWN = "desconhecido";
    private static final int LAB_TAG_MAX_LENGTH = 60;

    private final MeterRegistry registry;

    public MicrometerExtractionMetricsAdapter(MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void recordSuccess(String labName, String model, List<ConsistencyStatus> layerStatuses,
            Duration duration) {
        String lab = labTag(labName);
        String modelTag = modelTag(model);
        registry.counter(EXTRACTION, "status", "extracted", "lab", lab, "model", modelTag).increment();
        registry.timer(DURATION, "status", "extracted", "model", modelTag).record(duration);
        for (ConsistencyStatus status : layerStatuses) {
            String consistency = status == null ? UNKNOWN : status.name().toLowerCase(Locale.ROOT);
            registry.counter(LAYERS, "lab", lab, "model", modelTag, "consistency", consistency).increment();
        }
    }

    @Override
    public void recordFailure(String model, Duration duration) {
        String modelTag = modelTag(model);
        // Falhou antes de ler o laudo: o laboratório não é conhecido.
        registry.counter(EXTRACTION, "status", "failed", "lab", UNKNOWN, "model", modelTag).increment();
        registry.timer(DURATION, "status", "failed", "model", modelTag).record(duration);
    }

    /**
     * O nome vem do laudo, lido pela IA: é entrada não validada, e cada grafia viraria
     * uma série. Espaços são colapsados, o tamanho é limitado e a ausência tem nome; a
     * quantidade de laboratórios distintos é travada em ExtractionMetricsConfig.
     */
    static String labTag(String labName) {
        if (labName == null || labName.isBlank()) {
            return UNKNOWN;
        }
        String normalized = labName.trim().replaceAll("\\s+", " ");
        return normalized.length() <= LAB_TAG_MAX_LENGTH ? normalized : normalized.substring(0, LAB_TAG_MAX_LENGTH);
    }

    private static String modelTag(String model) {
        return model == null || model.isBlank() ? UNKNOWN : model;
    }
}
