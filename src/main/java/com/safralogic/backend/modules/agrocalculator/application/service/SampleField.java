package com.safralogic.backend.modules.agrocalculator.application.service;

import java.util.List;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;

/**
 * De que talhão é uma amostra do laudo (EXT-09): o da ligação feita na revisão; sem ligação, o
 * do laudo — salvo em laudo de várias amostras, em que cada uma pode ser de um talhão.
 */
final class SampleField {

    private SampleField() {
    }

    /** Várias linhas sem profundidade: são amostras, não camadas de um mesmo ponto. */
    static boolean isMultiSample(List<SoilAnalysisLayer> layers) {
        return layers.size() > 1 && layers.stream().anyMatch(layer -> layer.getDepthFromCm() == null);
    }

    /** O talhão da amostra, ou null quando ela ainda não foi ligada a um. */
    static Long of(SoilAnalysis report, SoilAnalysisLayer layer, boolean multiSample) {
        if (layer.getFieldId() != null) {
            return layer.getFieldId();
        }
        return multiSample ? null : report.getFieldId();
    }
}
