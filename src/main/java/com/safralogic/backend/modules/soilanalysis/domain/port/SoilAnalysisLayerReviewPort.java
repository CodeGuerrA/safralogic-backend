package com.safralogic.backend.modules.soilanalysis.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;

/** Uma camada por vez, para a revisão humana (EXT-08). */
public interface SoilAnalysisLayerReviewPort {

    Optional<SoilAnalysisLayer> findById(Long layerId);

    SoilAnalysisLayer save(SoilAnalysisLayer layer);
}
