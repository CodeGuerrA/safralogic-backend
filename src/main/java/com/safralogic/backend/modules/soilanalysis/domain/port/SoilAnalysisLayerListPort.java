package com.safralogic.backend.modules.soilanalysis.domain.port;

import java.util.List;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;

public interface SoilAnalysisLayerListPort {

    List<SoilAnalysisLayer> listBySoilAnalysisId(Long soilAnalysisId);
}
