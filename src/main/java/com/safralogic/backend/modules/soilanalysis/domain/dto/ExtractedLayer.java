package com.safralogic.backend.modules.soilanalysis.domain.dto;

import java.math.BigDecimal;

/**
 * Uma profundidade de amostragem do laudo. Os campos declared* são os índices
 * que o próprio laboratório imprime — servem de oráculo para reconferir a
 * leitura, e ficam nulos quando o laudo não os traz.
 */
public record ExtractedLayer(
        /** Identificação da amostra, quando o laudo usa amostras em vez de profundidades. */
        String sampleLabel,
        Integer depthFromCm,
        Integer depthToCm,
        ExtractedValue calcium,
        ExtractedValue magnesium,
        ExtractedValue potassium,
        ExtractedValue sodium,
        ExtractedValue aluminum,
        ExtractedValue potentialAcidity,
        ExtractedClay clay,
        BigDecimal phWater,
        /** Índice SMP: laudo do RS e de SC traz, e é o que indica calcário naquela região. */
        BigDecimal smpIndex,
        BigDecimal organicMatter,
        BigDecimal phosphorus,
        BigDecimal declaredSumOfBases,
        BigDecimal declaredTotalCec,
        BigDecimal declaredBaseSaturation,
        BigDecimal declaredAluminumSaturation) {
}
