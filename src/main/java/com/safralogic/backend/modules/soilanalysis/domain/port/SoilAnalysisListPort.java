package com.safralogic.backend.modules.soilanalysis.domain.port;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;

public interface SoilAnalysisListPort {

    Page<SoilAnalysis> listByField(Long fieldId, Pageable pageable);
    Page<SoilAnalysis> listByCycle(Long cycleId, Pageable pageable);
}
