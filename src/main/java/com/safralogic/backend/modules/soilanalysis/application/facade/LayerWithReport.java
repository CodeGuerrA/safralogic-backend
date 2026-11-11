package com.safralogic.backend.modules.soilanalysis.application.facade;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;

/** Uma camada do laudo com o próprio laudo: o que a facade entrega a quem usa os teores (cálculo, adubação). */
public record LayerWithReport(SoilAnalysisLayer layer, SoilAnalysis report) {
}
