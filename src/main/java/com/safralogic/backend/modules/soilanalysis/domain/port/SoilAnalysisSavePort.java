package com.safralogic.backend.modules.soilanalysis.domain.port;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;

public interface SoilAnalysisSavePort {

    SoilAnalysis save(SoilAnalysis soilAnalysis);
}
