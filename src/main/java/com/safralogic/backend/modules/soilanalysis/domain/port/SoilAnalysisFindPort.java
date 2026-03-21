package com.safralogic.backend.modules.soilanalysis.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;

public interface SoilAnalysisFindPort {

    Optional<SoilAnalysis> findById(Long id);
}
