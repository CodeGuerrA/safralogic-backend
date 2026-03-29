package com.safralogic.backend.modules.soilanalysis.domain.port;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;

public interface SoilAnalysisListPort {

    Page<SoilAnalysis> listByCycle(Long cycleId, Pageable pageable);

    List<SoilAnalysis> listByCycle(Long cycleId);
}
