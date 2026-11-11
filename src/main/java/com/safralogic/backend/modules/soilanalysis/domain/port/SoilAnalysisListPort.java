package com.safralogic.backend.modules.soilanalysis.domain.port;

import java.util.List;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

public interface SoilAnalysisListPort {

    PageResult<SoilAnalysis> listByCycle(Long cycleId, PageQuery pageQuery);

    List<SoilAnalysis> listByCycle(Long cycleId);

    /** Os laudos do ciclo mais os que têm alguma amostra ligada ao talhão (EXT-09). */
    PageResult<SoilAnalysis> listByCycleOrLinkedField(Long cycleId, Long fieldId, PageQuery pageQuery);
}
